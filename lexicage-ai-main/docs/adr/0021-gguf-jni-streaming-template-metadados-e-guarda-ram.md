# ADR 0021 — Motor GGUF/JNI: Streaming Token-a-Token Seguro, Template via Metadados GGUF e Guarda de RAM `1.4×`

- **Status:** Aceito
- **Data:** 2026-11-24
- **Etapa:** E22 (`e22-fechada`)

## Contexto
A auditoria técnica da camada nativa GGUF (`app/src/main/cpp/llama_android_jni.cpp`, `GgufInferenceEngine.kt` e `NativeLlmManager.kt`) identificou três pontos de severidade Alta:
1. O loop de geração JNI precisava de streaming token-a-token robusto (sem risco de `PendingException` no ART, sem travamento por bytes UTF-8 parciais ou tokens > 128 bytes e sem duplicação entre geração síncrona e streaming).
2. A seleção de template de chat dependia de heurística pelo nome do arquivo (quebrando modelos Gemma/Qwen3 quando renomeados) e truncava templates `tokenizer.chat_template` maiores que 2048 bytes no `llama_chat_apply_template` padrão.
3. A guarda de RAM antes de `nativeLoadModel` usava piso fixo de ~384 MB (insuficiente para modelos ~1,56 GB como `Qwen3-1.7B-Q6_K.gguf`, onde `1.4×` equivale a ~2,18 GB) e não orientava explicitamente o aluno a escolher uma quantização menor (`Q4_K_M`).

## Decisão
1. **Unificação e Blindagem do Streaming Token-a-Token em `llama_android_jni.cpp`:**
   - Unificar `nativeGenerate` e `nativeGenerateStream` em `run_gguf_generation(...)`, eliminando duplicação de código C++.
   - Adicionar `pop_valid_utf8_prefix` e `sanitize_utf8_for_jni` para emitir apenas sequências UTF-8 válidas e completas via `env->NewStringUTF(...)`, evitando crashes de CheckJNI e descartando bytes inválidos sem travar o stream.
   - Tratar `piece_len < 0` em `decode_token_piece` com realocação dinâmica quando um token ultrapassa 128 bytes.
   - Verificar e limpar `env->ExceptionCheck()` após `GetMethodID` e `CallVoidMethod` no callback `GgufTokenCallback.onToken`.
2. **Template Real pelos Metadados GGUF em `nativeFormatChatTemplate`:**
   - Ler `general.architecture`, `general.name` e `tokenizer.chat_template` (buffer inicial de 8192 bytes, com expansão automática) diretamente do modelo carregado via `llama_model_meta_val_str`.
   - Detectar Gemma (mesclando `system` em `user`) e Qwen3 (injetando `/no_think` quando ausente) pelos metadados GGUF, funcionando mesmo com arquivos renomeados.
   - Aplicar `llama_chat_apply_template` com o template do modelo e fazer fallback explícito para `"chatml"` caso o metadado esteja ausente ou não suportado.
   - Simplificar `NativeLlmManager.resolveGgufFormattedPrompt` para delegar ao template nativo via `resolveGgufPromptWithFallback`, mantendo `formatGgufPromptForModel` apenas como fallback Kotlin quando a lib nativa não está carregada.
3. **Guarda de RAM `1.4×` em `NativeLlmManager.estimateRequiredGgufRamBytes` / `checkGgufMemoryBudget`:**
   - Exigir `maxOf((modelFileBytes * 1.4).toLong(), modelFileBytes + kvCacheBytes + runtimeOverheadBytes)` antes de `nativeLoadModel`.
   - Exibir mensagem amigável em português sugerindo fechar outros aplicativos ou escolher uma quantização menor (`Q4_K_M`).

## Consequências
- **Positivas:** streaming token-a-token resiliente no ART, modelos GGUF renomeados preservam template correto, proteção real contra OOM kill em modelos Q6_K/Q8_0, compilação C++ verificada via NDK/CMake (`arm64-v8a` e `x86_64`).
- **Verificação:** `:app:buildCMakeDebug` (`arm64-v8a` e `x86_64`), `:app:compileDebugKotlin`, `scripts/check_design.sh` (0 violações) e testes unitários (`GgufJniAndStreamingE22Test`, `P0SecurityMigrationAndGgufTest`, `NativeLlmRobustnessE12Test`, `NativeLlmIntegrationTest`, `TwoPhaseStreamingE14Test`) 100% verdes.
