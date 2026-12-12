# ADR 0007: Correção de Bugs Críticos no Pipeline LLM, Parser, OCR, GGUF e Modelos Default

> **Status:** Aprovado (Etapa 4 — E4)  
> **Data:** 21/11/2026  
> **Contexto:** Auditoria técnica completa do pipeline de IA do LexiCage AI  
> **Referência Oficial:** [Gemini API Deprecations](https://ai.google.dev/gemini-api/docs/deprecations) (`gemini-2.0-flash` encerrado em 1º de junho de 2026; substituição oficial `gemini-3.6-flash`).

---

## Contexto e Problemas Identificados

Uma revisão detalhada da camada `com.example.data.llm` revelou bugs com impacto direto na aprendizagem do aluno e na latência do app:

1. **Inflação de SRS no fallback offline (`LLMManager.fallbackTutorNative`):** Quando a IA falhava, todos os lemas candidatos eram aprovados como `TutorVerdict(it, true)`, além de vazar sufixo técnico `[$reason]` na bolha do chat e conter português misturado ao italiano (*"la nossa conversazione"*).
2. **Descarte de `grammarTip` string e vazamento de `"null"` (`TutorTurnParser`):** `JSONObject.optString` no Android retorna `"null"` para valores JSON `null`, e `grammarTip` como string era ignorado.
3. **Sucesso falso no OCR (`performHandwritingOcr`):** Sem chave Gemini, devolvia `Result.success` com frase demo fixa, fazendo o aluno receber análise de um texto que não escreveu.
4. **Placeholder falso no GGUF (`GgufInferenceEngine`):** `loadModel` retornava `true` mesmo com `nativeContextPtr == 0L`, `generate()` retornava texto placeholder em vez de falhar, e `loadLibrary("ggml")/("llama")` era código morto.
5. **Orçamento curto e temperatura ignorada no on-device (`NativeLlmManager`):** `setMaxTokens(1024)` estourava com system prompt + histórico + saída JSON em modelos `ekv2048`.
6. **Modelos default descontinuados:** `gemini-2.0-flash`, `gemini-1.5-*`, `gemini-2.0-pro`, `mixtral-8x7b-32768` e `gemma2-9b-it` causavam 404 silenciosos.
7. **Timeout de 15s do Ollama em celular real e cascata sem teto:** `10.0.2.2` entrava na cascata sem flag explícito, sem checagem de conectividade e sem timeout global ou short-circuit em `401/403/400`.
8. **Normalização e busca de lemas (`UsageEvaluator` / `TutorTurnParser` / `fetchAvailableGeminiModels`):** Apóstrofo tipográfico `’` não era separado, `detectLemmaCandidates` era O(lemas × formas), e `fetchAvailableGeminiModels` não paginava nem filtrava modelos não-texto e mascarava erros como sucesso.

---

## Decisões Tomadas

1. **Fallback sem julgamento:** `fallbackTutorNative` retorna `verdicts = emptyList()`, texto 100% em italiano limpo e registra `reason` apenas via `Log.w`.
2. **Parser null-safe e polimórfico:** Adição de extensão `JSONObject.str(vararg keys)` checando `isNull(k)` e suporte a `grammarTip` como objeto ou string; `sanitizeFallback` passa a suportar aspas escapadas.
3. **Falha explícita em OCR e GGUF:** `performHandwritingOcr` sem chave retorna `Result.failure`; `GgufInferenceEngine.loadModel` retorna `nativeContextPtr != 0L` e `generate()` lança `IllegalStateException` sem lib nativa.
4. **Contexto 2048 no on-device:** `NativeLlmManager` usa `setMaxTokens(2048)`, aplica corte de orçamento de tokens antes da inferência e aceita/propaga configuração de temperatura quando suportado.
5. **Modelos dinâmicos e fallback único atual:** Substituição da lista morta por fallback único oficial (`gemini-3.6-flash`), filtragem de modelos não-texto em `fetchAvailableGeminiModels` com paginação (`pageSize=1000` + `nextPageToken`) e retorno de `Result.failure` em erro; Groq defaults atualizados para `llama-3.3-70b-versatile` e `llama-3.1-8b-instant`.
6. **Ollama opt-in e teto global:** Adição de `ollamaEnabled: Boolean = false` em `LLMConfig` (ativado automaticamente quando o usuário seleciona `LLMProvider.OLLAMA`), `connectTimeout(2s)` para Ollama, verificação de conectividade online, short-circuit em HTTP `400/401/403` e `withTimeout(25_000L)` global no turno do tutor.
7. **Normalização Unicode + Índice Invertido:** Regex `[\p{P}\p{S}]` + comparação sem diacríticos para detecção de candidatos + índice invertido forma → lemas em `UsageEvaluator`.

---

## Consequências

- **Positivas:** Fim da inflação artificial do SRS, fim de vazamento de `"null"` e texto demo, eliminação de latência de 15s em celular real e detecção de lemas O(tokens).
- **Ajustes de testes:** Os testes unitários legados que assertavam o comportamento antigo (`gemini-2.0-flash` em `ExampleRobolectricTest` e `Result.success` no OCR sem chave em `ExampleRobolectricTest`/`LlmAndSpeechPipelineTest`) serão atualizados conforme este ADR.
