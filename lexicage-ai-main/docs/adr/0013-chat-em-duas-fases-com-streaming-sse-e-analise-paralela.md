# ADR 0013 — Chat do Tutor em Duas Fases com Streaming SSE Real e Análise Pedagógica Isolada

- **Status:** Aceito e Implementado (Etapa 14 — `e14-fechada`)
- **Data:** 22/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

O fluxo atual de `LLMManager.generateTutorTurn` solicita ao LLM um único payload JSON contendo simultaneamente a resposta conversacional em italiano e todos os metadados pedagógicos (`reply_translation`, `needs_correction`, `corrected_text`, `verdicts`, `new_words`, `grammar_tip`, `rolling_summary`). Isso causa dois problemas documentados na Seção 4 da auditoria:
1. O aluno não recebe feedback visual enquanto o JSON completo não termina (TTFT elevado), apesar de `BaseViewModel.streamingReplyText` já existir na camada de UI.
2. Modelos compactos (especialmente on-device 1B–1.7B) degradam a naturalidade conversacional ou truncam/copiam o schema JSON quando precisam produzir ambos em uma única passada.

## Opções Consideradas

1. **Manter chamada única JSON com parser incremental de campo `reply`:** complexo, frágil quando o modelo reordena chaves JSON (ex.: emite `verdicts` antes de `reply`), e não alivia a sobrecarga cognitiva em modelos pequenos.
2. **⭐ Arquitetura em 2 Fases (Texto puro em streaming + JSON de análise isolado) com feature flag:**
   - **Fase 1:** chamada leve em texto puro (italiano) via SSE (`:streamGenerateContent?alt=sse` no Gemini, `stream: true` em OpenAI-compat e NDJSON no Ollama), emitindo chunks acumulados para `onStreamingChunk` em tempo real.
   - **Fase 2:** chamada estruturada com `buildTutorAnalysisJsonSchema()` (`snake_case`) gerando tradução, correção, veredictos SRS, vocabulário novo e resumo. Se falhar, preserva integralmente o `replyText` da Fase 1 com `verdicts = emptyList()`.
   - Controlada por `LLMConfig.twoPhaseStreamingEnabled = true` para rollback instantâneo sem alterar o banco de dados.

## Decisão

Adotar a **Opção 2** (Arquitetura em 2 Fases com streaming real via extensão retrocompatível `LlmBackend.stream(...)` e `FallbackChain.runStream(...)`).

## Consequências

- **Positivas:** resposta visível em sub-segundo no chat; maior fidelidade de JSON na Fase 2; degradação graciosa sem perda de resposta; prepara o contrato `LlmBackend.stream(...)` para streaming on-device futuro (`BUR-08` / LiteRT-LM).
- **Trade-offs:** 2 chamadas curtas por turno em provedores online (com prompts menores e mais focados); controlado por feature flag `twoPhaseStreamingEnabled` e respeitando integralmente `allowCloudFallbackInNative`.
