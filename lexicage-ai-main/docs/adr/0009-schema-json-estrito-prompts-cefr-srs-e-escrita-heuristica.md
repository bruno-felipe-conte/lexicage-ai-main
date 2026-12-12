# ADR 0009: Schema JSON Estrito em `snake_case`, Prompt CEFR + `GrammarRule`, Priorização SRS e Análise Heurística Honesta

> **Status:** Aprovado (Etapa 10 — E10)  
> **Data:** 21/11/2026  
> **Contexto:** Seção 4 da auditoria técnica (Prompts e Contrato JSON).

---

## Decisões Tomadas

1. **Contrato JSON em `snake_case` com `responseSchema`:**
   - Criado `TutorTurnSchema.buildTutorTurnJsonSchema()` passado via `LlmRequest.schema` no `generateTutorTurn`.
   - `maxTokens` elevado de `500` para `900` para evitar truncamento do JSON estruturado.
   - `TutorTurnParser` suporta `snake_case` (`new_words`, `translation_pt`, `grammar_tip`, `explanation_pt`) mantendo retrocompatibilidade com sinônimos legados.
2. **Enriquecimento Pedagógico e Anti-Injection no `ContextPackBuilder`:**
   - Inclusão do nível CEFR estimado (`A1`–`C1`), lista de códigos válidos de `GrammarRule`, formato explícito de `grammar_tip`, regra para mensagens em português e sanitização de `rollingSummary` (≤ 200 chars, sem aspas/quebras, delimitado por `<resumo>...</resumo>`).
   - Parâmetro opcional `srsDueOrRecentWords` para priorizar palavras vencidas ou recentes no SRS antes do restante da lista.
3. **Análise de Escrita Heurística Transparente (`WritingAnalysisResult.isHeuristic`):**
   - `generateNativeWritingAnalysis` define `isHeuristic = true`, `overallScore = 0`, detecta `"perche"` (sem acento) além de `"perchè"` e remove recomendações fixas da frase demo.
   - `WritingLabScreen` oculta a nota numérica quando `isHeuristic == true`, exibindo o selo honesto `"Heurística Local"`.
