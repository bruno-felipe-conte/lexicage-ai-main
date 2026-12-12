# ADR 0008: Arquitetura Unificada de Backends LLM (`LlmBackend` + `FallbackChain`), Cancelamento Cooperativo e Estúdio em Blocos

> **Status:** Aprovado (Etapa 9 — E9)  
> **Data:** 21/11/2026  
> **Contexto:** Seção 2 e Item 1.8 da auditoria técnica do pipeline de IA do LexiCage AI.

---

## Contexto e Problemas

1. **Duplicação massiva em `LLMManager.kt`:** Chamadas para Gemini (~6x), OpenAI-compat (~5x) e Ollama (~4x) estavam duplicadas entre `generate`, `generateTutorTurn`, `generateFreeformPrompt` e `enrichBilingualStoryWithOutcome`, com 4 ordens de fallback divergentes e todas as falhas colapsando em `null` sem causa tipada.
2. **Normalização inconsistente de turnos:** Apenas o Gemini normalizava alternância `user`/`model` iniciando em `user`; outros provedores podiam receber histórico inválido ou duplicar a mensagem atual se ela já estivesse no final do histórico.
3. **Sem cancelamento de rede:** `client.newCall(request).execute()` bloqueava a thread de IO mesmo quando o usuário saía da tela ou o `withTimeout` cancelava a coroutine.
4. **Estúdio de leitura (`enrichBilingualStoryWithOutcome`):**
   - No modo `NATIVE`, Gemini era tentado duas vezes (passos 2 e 5).
   - Textos longos em 1 única chamada de `4096` tokens com `readTimeout = 25s` causavam timeout ou JSON truncado com omissão de frases.

---

## Decisões Tomadas

1. **Contratos Tipados (`LlmBackendArchitecture.kt`):**
   - `sealed interface LlmError`: `Offline`, `Auth`, `Blocked`, `Timeout`, `RateLimit(retryAfterMs)`, `Http(code)`, `Parse`, `NotConfigured`, `Other(message)`.
   - `sealed interface LlmResult`: `Ok(text, label)` e `Fail(error)`.
   - `data class LlmRequest`: `system`, `turns`, `temperature`, `maxTokens`, `json`, `schema`.
   - `interface LlmBackend` com implementações únicas: `GeminiLlmBackend`, `OpenAiCompatLlmBackend`, `OllamaLlmBackend`, `NativeOnDeviceLlmBackend`.
2. **Cancelamento Cooperativo (`Call.await()`):**
   - Extensão `suspend fun Call.await(): Response` com `suspendCancellableCoroutine` + `cont.invokeOnCancellation { cancel() }`.
3. **Normalização Única (`TurnNormalizer`):**
   - Todos os provedores recebem turnos alternados iniciando em `user`, fundindo turnos consecutivos do mesmo papel e evitando duplicar `userMessage` se já constar no último turno do histórico.
4. **Cadeia Única (`FallbackChain`):**
   - Ordem determinística por provedor selecionado, pulando backends `!isConfigured` ou online sem rede, com `withTimeoutOrNull` global e inclusão do backend `native` antes do fallback enlatado no tutor.
5. **Estúdio de Leitura em Blocos (Item 1.8):**
   - Segmentação local via `StoriaJsonCodec.buildOfflineSkeleton` (preservando 100% das frases originais).
   - Enriquecimento paralelo limitado (`Semaphore(3)`) por bloco via `FallbackChain`, solicitando apenas tradução e glossário.
   - Validação de cobertura garantindo que a concatenação dos `testoIt` corresponda integralmente ao texto original normalizado.

---

## Consequências

- **Positivas:** Redução drástica de código duplicado em `LLMManager.kt`, cancelamento real de requisições HTTP, diagnóstico estruturado de erros e Estúdio resiliente para textos longos sem perda de frases.
- **Compatibilidade:** Todas as assinaturas públicas de `LLMManager` são preservadas sem quebra de contratos com a UI ou testes existentes.
