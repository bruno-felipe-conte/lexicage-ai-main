# ADR-0053 — Ranking OpenRouter/OpenCode, Resiliência JSON no Chat & Bateria Exaustiva (`E63`)

- **Data:** 06/12/2026
- **Status:** Aceita (`/auto-process RECOMENDADAS`)
- **Base:** `e62-fechada` (`ef57ec1`, `Room v17`)
- **Requisitos:** `RF-211..RF-215`, `RNF-67`

## Contexto e Motivação
Durante o `/discover` e diagnóstico inicial ao vivo com OpenRouter (`https://openrouter.ai/api/v1`), OpenCode (`https://opencode.ai/inference`) e os modelos locais `gemma-3-1B-it-QAT-Q4_0.gguf` e `Qwen3-1.7B-Q6_K.gguf`, identificamos três pontos de fragilidade que precisam de correção e cobertura exaustiva:
1. A listagem `GET /models` no OpenRouter retorna modelos na ordem de catálogo (com opções experimentais/alpha primeiro), enquanto `"openrouter/free"` e `"openrouter/auto"` entregam roteamento estável e compatibilidade gratuita imediata; no OpenCode, modelos `-free` e `big-pickle` precisam de prioridade antes de modelos bilhetados (`HTTP 402`).
2. Modelos *reasoning*/thinking podem emitir blocos `<think>...</think>` ou vírgulas extras em `generateReplyHints` (`"Como responder?"`) e `WordCardEnrichmentService.parseAiResponseToCard` (tradução, pronúncia PT-BR silabada e conjugação de palavras), além de alguns upstreams OpenAI-compat rejeitarem `response_format: {"type":"json_object"}` com `HTTP 400`.
3. Falta uma suíte permanente dedicada exclusivamente a provar **todas** as funções do Chat de Conversa em bloco único, complementada por bateria real em nuvem (OpenRouter primeiro, OpenCode segundo) e execução real dos dois modelos GGUF leves usando `llama.cpp`.

## Decisões
1. **`RF-211` (Ranking Inteligente + Fallback do Mesmo Provedor):**
   - `ApiKeyAutoDetector.rankOpenAiCompatModels(baseUrl, models)` ordena para `openrouter.ai`: `"openrouter/free"` → `"openrouter/auto"` → sufixos `":free"` → demais; para `opencode.ai`: modelos `"-free"` e `"big-pickle"` primeiro.
   - `applyDetectionToConfig` preenche `customFallbackModels` apenas com modelos compatíveis do mesmo provedor (máx. 3), preservando estritamente a regra anti-Groq em provedores externos.
2. **`RF-212` (Resiliência JSON & `response_format` Retry):**
   - `OpenAiCompatLlmBackend.complete` detecta `HTTP 400` específico de rejeição de `response_format`/`json_object`/`structured output` e refaz 1 tentativa imediata no mesmo modelo sem `response_format`.
   - `LLMManager.generateReplyHints` passa a usar `parseJsonObjectWithRepair` com suporte a `hints`/`suggestions`, `target`/`phrase`/`text` e `translation_pt`/`translationPt`/`translation`.
   - `WordCardEnrichmentService.parseAiResponseToCard` remove `<think>...</think>` antes do corte de JSON e usa fallback para `TutorTurnParser.repairJsonObject` em caso de `JSONException`.
3. **`RF-213..RF-215` & `RNF-67`:**
   - Criação da suíte permanente determinística `E63ChatExhaustiveCoverageTest` (`0` chaves, `0` rede externa), bateria ao vivo em nuvem com chaves efêmeras por variável de ambiente, validação real dos 2 `.gguf` via `llama.cpp` compilado em `scratch/` e relatório artefato completo sem exposição de credenciais.

## Consequências e Reversão
- Zero migrations Room (`v17` mantido).
- Rollback atômico via `git checkout e62-fechada`.
