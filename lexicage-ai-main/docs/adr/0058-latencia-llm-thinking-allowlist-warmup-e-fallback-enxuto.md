# ADR 0058 — Latência do Tutor: `thinkingConfig` por Allowlist, Warmup On-Device e Fallback Enxuto

- **Data:** 2026-12-11
- **Status:** Aceita
- **Contexto:** A análise de design/UX/LLM (`ANALISE_DESIGN_UX_LLM.md`, seções 5 e 7) mediu o tempo até o 1º token (TTFT) como principal gargalo da conversa. As causas: (a) modelos Gemini 2.5 Flash/Flash-Lite gastam tokens de raciocínio ("thinking") antes de responder na Fase 1; (b) o modelo on-device é carregado só no 1º envio; (c) `maxTokens` on-device fixo (512) e contexto de documento extenso no perfil ON_DEVICE; (d) cadeias de fallback longas (até 12 candidatos), `connectTimeout` de 15s e nenhum limite para o 1º chunk SSE; (e) `StringBuilder.toString()` a cada delta do streaming; (f) consultas Room sequenciais na montagem do contexto. O `AGENTS.md` proíbe injetar `thinkingConfig` globalmente (modelos que não suportam o campo retornam HTTP 400) e exige `maxTokens >= 2048` nas Fases 1 e 2 em nuvem.

## Decisão

1. **`thinkingConfig` somente por allowlist explícita (P2):**
   - `LlmRequest` ganha `thinkingBudget: Int? = null`. A Fase 1 envia `thinkingBudget = 0`; as demais chamadas não mudam.
   - `GeminiLlmBackend` só injeta `generationConfig.thinkingConfig.thinkingBudget` quando o modelo efetivo está em `GeminiThinkingPolicy.THINKING_BUDGET_ALLOWLIST` = `{gemini-2.5-flash, gemini-2.5-flash-lite}` (id exato, sem `models/`; variantes `-latest`/datadas ficam de fora porque o código não as normaliza).
   - Se mesmo assim o Gemini responder HTTP 400 citando o campo (`thinking`), o mesmo modelo é tentado **uma única vez** sem o campo antes de seguir o fallback.
   - **Isto não altera a regra do `AGENTS.md`:** continua proibida a injeção global; a allowlist é a única porta de entrada e precisa ser ampliada explicitamente (com teste) para incluir outro modelo.

2. **Warmup on-device e estado "Preparando modelo" (P3):**
   - `NativeLlmManager.warmUp()` carrega o modelo ativo sob `engineMutex` e, no GGUF, gera 1 token com um prompt fixo curto (saída descartada). É idempotente por modelo e não roda em paralelo (`warmupMutex`).
   - Estado exposto como `warmupState: StateFlow<NativeWarmupState>` (`IDLE/PREPARING/READY/FAILED`) e `isPreparingModel: StateFlow<Boolean>` (também ligado durante a carga feita pela 1ª geração sem warmup).
   - `scheduleWarmUp()` / `setActiveModelId(id, warmUpAfter = true)` disparam o warmup em segundo plano; `LLMManager.warmUpNativeModel(config)` é o atalho para a camada de UI.

3. **Orçamento on-device (P5) — somente provedor NATIVE:**
   - Fase 1 NATIVE: `maxTokens` por tamanho de resposta — SHORT 160 / MEDIUM 220 / LONG 400.
   - `ContextBudgetProfile.ON_DEVICE`: `maxDocumentContextChars` 2.000 → 1.100 e novo `maxDocumentSummaryChars` = 250 (CLOUD mantém 700).
   - **Nuvem não muda:** Fases 1 e 2 seguem com `maxTokens = 2048`. Para que um fallback NATIVE → nuvem não herde o orçamento curto, `LlmRequest.cloudMaxTokens` aplica o piso de 2048 em qualquer backend não-NATIVE (`LlmRequest.forBackend`).

4. **Fallback enxuto e timeouts (P12):**
   - `connectTimeout` 15s → 5s (`readTimeout` permanece 25s; `ApiHealthDiagnostic` mantém o seu `readTimeout >= 25s`).
   - Streaming em nuvem (Gemini e OpenAI-compatível): `FirstChunkWatchdog` cancela a chamada se o 1º chunk SSE não chegar em 8s e mapeia para `LlmError.Timeout` (Gemini também aplica cooldown ao modelo).
   - Lista de modelos candidatos limitada a 3 por provedor (`DEFAULT_MAX_CANDIDATE_MODELS`); o isolamento por provedor e a preservação de `primaryFailure` no `FallbackChain` não mudam.
   - O último modelo que funcionou por provedor é lembrado em `SharedPreferences` separado (`lexicage_llm_runtime_prefs`). No Gemini ele é o 2º candidato, logo após o modelo escolhido pelo usuário (nunca o substitui após reiniciar); na API customizada (OpenAI-compatível) a ordem configurada é mantida e ele só ocupa a última vaga quando ficaria fora do limite de 3, e apenas se ainda pertencer à lista isolada daquele provedor.
   - `LLMConfig.analysisModel` (padrão `gemini-2.5-flash-lite` no Gemini; demais provedores usam o modelo principal) é usado pela Fase 2 via `LlmRequest.geminiModelOverride`, sem disparar `onModelAutoSwitched` nem contaminar o "último modelo saudável" da Fase 1.
   - O retry de completude da Fase 2 pede apenas os campos ausentes (`reply_translation`, `new_words`, `usage_feedback`, `grammar_tip`).
   - Fase 2 on-device passa a ser opt-in (`LLMConfig.onDevicePhase2Enabled = false` por padrão), também no fluxo síncrono `runTwoPhaseTutorTurn`.
   - `isGenerating` já é liberado ao final da Fase 1 (`onBeforePersistAiReply` + Fase 2 assíncrona no `ChatRepository`); nenhuma mudança foi necessária.
   - O id padrão do modelo Gemini fica centralizado em `LlmModelDefaults.DEFAULT_GEMINI_MODEL`; `LlmSettingsRepository` migra ids obsoletos (`gemini-1.0*`, `gemini-1.5*`, `gemini-2.0*`, `gemini-pro`) para o padrão e regrava a preferência.

5. **Streaming e contexto (#14, #11):**
   - `FallbackChain.runStream` emite o 1º snapshot imediatamente e depois no máximo 1 a cada 48 ms, sempre emitindo o texto final completo.
   - `ChatRepository` executa as consultas Room independentes em paralelo (`coroutineScope`/`async`), usa consultas `IN (...)` (`LemaOcorrenciaDao.getLemaIdsForDocumentos`, `DocumentoDao.getDocumentosByIds`) e memoiza o mapa lema → formas por snapshot de lemas.

6. **Quantização recomendada:** importações `.gguf` passam a recomendar **Q4_0** (kernels ARM otimizados no llama.cpp) com **Q4_K_M** como alternativa (`NativeLlmModelSpec.RECOMMENDED_GGUF_QUANTIZATION`).

## Consequências

- TTFT menor na Fase 1 dos modelos Gemini da allowlist e menor tempo total no on-device (respostas curtas, contexto menor, sem Fase 2 por padrão).
- Provedor fora do ar falha em ~5s (conexão) ou ~8s (1º chunk) e segue para no máximo 3 candidatos, em vez de esperar até 25s por modelo em cadeias longas.
- Risco: modelos de raciocínio pesado fora da allowlist podem passar de 8s sem o 1º chunk em prompts grandes; nesse caso a cadeia avança para o próximo candidato (e o Gemini aplica cooldown ao modelo).
- O warmup consome RAM/CPU ao abrir a conversa com provedor NATIVE; ele respeita o mesmo `engineMutex` e é liberado junto com o motor (`releaseEngineLocked`).
- Invariantes do `AGENTS.md` preservadas: fallbacks isolados por provedor, `primaryFailure` preservado, `maxTokens >= 2048` em nuvem nas Fases 1 e 2, `thinkingConfig` apenas por allowlist, `LlmError` singletons como `data object`, `readTimeout >= 25s` no `ApiHealthDiagnostic` e prompts `compactOnDevice` para modelos locais pequenos.
