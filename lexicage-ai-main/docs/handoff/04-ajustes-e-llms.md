# LexiCage AI — Área 04: Ajustes, APIs de Nuvem e LLMs Nativos (Handoff 04)

> **Pré-requisito:** Leia junto com [`./00-arquitetura-global-e-navegacao.md`](./00-arquitetura-global-e-navegacao.md).  
> **Escopo:** Aba **Ajustes** (`activeTab == 3`), roteamento multi-backend (`Gemini` / `Custom OpenAI` / `Ollama` / `Nativo Offline`), motor dual `.litertlm` + `.gguf` (`llama.cpp` JNI), proteção de RAM/segredos e 6 temas.

---

## 1. Estado Atual (Única Fonte da Verdade)

### 1.1 Arquitetura de Roteamento Multi-Backend (`LLMManager` + `NativeLlmManager`)

```mermaid
flowchart TD
    Req["LlmRequest (Chat / Análise / Enriquecimento)"] --> Router["LLMManager › FallbackChain"]
    Router --> Check{"config.provider"}

    Check -->|GEMINI| Gemini["GeminiLlmBackend (OkHttp SSE / JSON)"]
    Gemini -->|HTTP 404| ListModels["GET /v1beta/models -> rankGeminiChatModels"]
    ListModels --> RetryGem["Auto-Fallback até 8 candidatos (onModelAutoSwitched)"]
    Gemini -->|HTTP 429 / 503| RetryGem

    Check -->|CUSTOM_API| Custom["OpenAiCompatLlmBackend (Groq / OpenRouter / Custom)"]
    Check -->|OLLAMA| Ollama["OllamaLlmBackend (HTTP local)"]

    Check -->|NATIVE| Native["NativeLlmManager (Dual-Engine)"]
    Native --> HeaderCheck{"Header == 'GGUF'?"}
    HeaderCheck -->|Sim| RamGuard["checkGgufMemoryBudget (availMem >= arquivo + KV + overhead)"]
    RamGuard -->|OK| Gguf["GgufInferenceEngine -> libllama_android.so (llama.cpp JNI)"]
    RamGuard -->|Insuficiente| RamErr["Erro claro sem crash nativo"]
    HeaderCheck -->|Não| LiteRT["Google AI Edge LiteRT-LM (GPU com crash-guard -> CPU)"]
    Native -->|Falha nativa e allowCloudFallbackInNative| CloudFallback["Fallback automático para Gemini"]
```

### 1.2 Formatação de Prompt GGUF e Proteção `<think>` (`NativeLlmManager`)
- `NativeLlmManager › formatGgufPromptForModel(modelHint, systemInstruction, prompt)` seleciona o formato por família do modelo:
  - **Gemma (`gemma`):** `<start_of_turn>user\n...<end_of_turn>\n<start_of_turn>model\n` (fundindo `systemInstruction` no 1º turno do usuário).
  - **Llama 3 (`llama`):** `<|begin_of_text|><|start_header_id|>system|user|assistant<|end_header_id|>...<|eot_id|>`.
  - **Qwen / ChatML (default):** `<|im_start|>system|user|assistant...<|im_end|>`. Para modelos `qwen3`, injeta automaticamente `/no_think` quando não há diretiva explícita, evitando gasto de tokens de raciocínio oculto; `ThinkTagStreamFilter` limpa quaisquer blocos `<think>...</think>` remanescentes tanto em `generateNativeResponse` quanto em `streamNativeResponse`.
- **Guard de RAM:** `checkGgufMemoryBudget(modelFileBytes, getAvailableDeviceRamBytes(), ON_DEVICE_MAX_TOKENS)` valida `ActivityManager.MemoryInfo.availMem` antes de `gguf.loadModel(...)`, retornando erro amigável em vez de OOM nativo, e `generateNativeResponse` registra no `Log.i` o tempo e `tok/s` estimado.
- **Segredos (`SecretCipher`):** `geminiApiKey`, `customApiKey` (`LlmSettingsRepository`) e `hf_token` (`NativeLlmManager`) são cifrados via Android Keystore.
- **Build JNI (`app/build.gradle.kts` + `CMakeLists.txt`):** compila `libllama_android.so` para `arm64-v8a` e `x86_64`.

---

## 2. Backlog da Área Ajustes & LLMs

| ID | Pri | Item | Critério de Pronto |
| :--- | :---: | :--- | :--- |
| `LLM-01` | P0 | Benchmark em smartphone ARM64 físico com `Qwen3-1.7B-Q6_K.gguf` (~1,56 GB) validando guard de RAM e medindo `tok/s` real | `tok/s` e pico de RAM registrados sem crash |
| `LLM-02` | P1 | Streaming token-a-token no JNI (`llama_android_jni.cpp`) exposto via `callbackFlow` com flag de cancelamento | Chat GGUF exibe tokens em tempo real e permite interromper |
| `LLM-03` | P1 | Ler `tokenizer.chat_template` dos metadados GGUF via `llama_chat_apply_template` (com `formatGgufPromptForModel` como fallback) | Modelo `.gguf` renomeado usa o template embutido correto |
| `LLM-04` | P1 | Gemini 429/503 inteligente: cachear modelo saudável, respeitar `Retry-After` com backoff + jitter e cooldown por modelo | Máximo de 2 tentativas por requisição fora de `HTTP 404` |
| `LLM-05` | P2 | Conferência visual do card `ProviderSelectCard` selecionado nos 6 temas (especialmente `Cupertino Pure`) | Screenshot validado sem contorno duplo |

---

## 3. Arquivos, Símbolos e `testTag` Canônicas

| Símbolo | `testTag` | Papel |
| :--- | :--- | :--- |
| `AjustesScreen` (IA Nuvem/Offline) | `ai_connection_status_card`, `ai_mode_cloud_btn`, `ai_mode_offline_btn`, `gemini_settings_card`, `gemini_api_key_field`, `save_gemini_key_btn`, `gemini_connection_ok_banner`, `gemini_connection_error_banner`, `native_llm_card`, `open_native_catalog_btn`, `ai_advanced_toggle` | Alternância rápida Nuvem vs Offline e teste real Gemini |
| `AjustesScreen` (IA Avançada) | `llm_providers_card`, `refresh_gemini_models_btn`, `custom_api_card`, `ollama_card`, `switch_ollama_enabled`, `switch_allow_cloud_fallback_native`, `switch_two_phase_streaming` | Provedores avançados e flags de roteamento |
| `NativeLlmCatalogCard` | `toggle_hf_token_btn`, `hf_token_input`, `save_hf_token_btn`, `activate_model_btn_${id}`, `test_model_btn_${id}`, `uninstall_model_btn_${id}`, `download_model_btn_${id}`, `import_model_btn_${id}` | Gestão de catálogo `.litertlm` e `.gguf` + token Hugging Face |
| `AjustesScreen` (Preferências e Dados) | `ui_language_selector_card`, `theme_selector_card`, `study_rhythm_settings_card`, `daily_goal_chip_${goal}`, `switch_daily_reminder_enabled`, `retention_card`, `confirm_reset_srs_btn`, `confirm_wipe_all_data_btn`, `cancel_reset_dialog_btn` | Idioma UI, 6 temas, ritmo diário e reset/wipe seguro |
