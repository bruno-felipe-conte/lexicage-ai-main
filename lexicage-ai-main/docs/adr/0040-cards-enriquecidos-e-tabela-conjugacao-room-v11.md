# ADR 0040 — Cards de Palavra Enriquecidos, Tabela de Conjugação Verbal & Cache Room `v11`

- **Data:** 01/12/2026
- **Status:** Aceito (Etapa `E50` via `/auto-process`)
- **Contexto:** `RF-124`, `RF-125`, `RF-126`, `RNF-44` e contrato `E49 → E50 → E51`.

## Decisão
1. **Nova tabela Room estritamente aditiva (`v10 → v11`, `MIGRATION_10_11`):**
   - Criar `word_card_cache` (`WordCardCacheEntity` + `WordCardCacheDao`) sem alterar nenhuma tabela existente (`lemas`, `documentos`, `conversas`, `mensagens`, etc.).
   - Chave primária `cacheKey = "<lang>|<word_lowercase>|<native_lang>"` com índices em `languageCode` e `lemmaId`.
   - Somente respostas válidas (`source = "AI"`) são persistidas no cache permanente; falhas de rede geram `LOCAL_FALLBACK` transitório em memória sem corromper o cache.
2. **Tabela de conjugação adaptada pelo idioma (`LanguagePreset.supportsConjugationTable`):**
   - Para idiomas flexionados (`it`, `es`, `fr`, `pt`, `en`, `de`, `nb`, `ru`, `ja`, etc.), a tabela estruturada exibe seções de tempos verbais destacando a linha cuja flexão corresponde à palavra tocada (`isHighlighted = true`, `word_card_conjugation_active_row`) além do infinitivo, grupo/conjugação e forma específica (`word_card_conjugation_highlight_badge`).
   - Para idiomas analíticos/isolantes (`zh`, `th`), exibe nota linguística sobre partículas/aspecto quando a palavra é verbo sem gerar flexões artificiais.
3. **Componente reutilizável `EnrichedWordCardModal`:**
   - Renderizado no nível raiz de `LexiCageApp` (`MainActivity.kt`) e acionável tanto por `LexicoScreen` (`LemmaCard` e `PalaceWordDetailDialogModular`) quanto pelo Tetris da Conversa na `E51`.
   - Expõe ações diretas `Praticar no Chat` e `Praticar na Escrita` (conectado ao slot `preloadedPracticeWord` de `WritingLabScreen`).

## Plano de Reversão (`v11 → v10`)
- Em rollback de emergência: `DROP TABLE IF EXISTS word_card_cache` ou `git checkout e49-fechada` (dados prévios de `lemas`, `documentos` e `conversas` permanecem integralmente preservados).
