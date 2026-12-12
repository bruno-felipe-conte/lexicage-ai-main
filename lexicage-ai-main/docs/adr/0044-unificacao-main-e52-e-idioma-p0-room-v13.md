# ADR 0044 — Unificação `e52.1-estabilizacao-fechada` + `e49.1-idioma-p0-fechada` e Room `v12 → v13` (`E53`)

- **Data:** 03/12/2026
- **Status:** Aceito e Em Implementação (`e53-unificacao-idioma-p0`, worktree `../lexicage-e49`)
- **Base de Merge:** `e52.1-estabilizacao-fechada` (`main`) + `e49.1-idioma-p0-fechada` (`e49-idioma-p0`)
- **Supercede / Unifica:** [`ADR 0038`](0038-configuracoes-em-categorias-escrita-exclusiva-e-idiomas-hibridos.md), [`ADR 0040`](0040-cards-enriquecidos-e-tabela-conjugacao-room-v11.md), [`ADR 0041`](0041-tetris-vocabulario-game-boy-e-progresso-room-v12.md), [`ADR 0042`](0042-ponte-estudo-llm-externa-prompt-e-json-sync-v1.md), [`ADR 0043`](0043-idioma-nativo-ptbr-alvo-configuravel-e-p0-flashcards-chat.md)

---

## 1. Contexto

Duas frentes paralelas fecharam com sucesso e zero violações a partir de `e48-fechada`:
- Trilha `main` (`e49..e52.1`): hub de Configurações em 6 categorias (`AjustesScreen`), modo exclusivo da aba Escrita (`TYPED`/`HANDWRITING`), 11 idiomas + BCP-47 customizado (`UserLanguageProfileRepository`), Cards Enriquecidos & Conjugação (`v11` / `word_card_cache`), Tetris "Game Boy" (`v12` / `vocab_tetris_*`), Ponte LLM Externa (`lexicage_sync_v1`) e Auditoria Extrema (`BUG-004..BUG-012` + `e52.1-estabilizacao-fechada`).
- Trilha `e49-idioma-p0` (`e49.1-idioma-p0-fechada`): idioma nativo estritamente fixo em `pt-BR` (`NativeLanguage`), remoção completa de italiano implícito em Kotlin/XML/Room/prompts/voz/OCR, `LanguageCatalog` + `StudyLanguageSettings` (`targetLanguage = null` em instalação limpa), estados vazios editoriais, `FSRS.previewIntervals`, `SrsRatingBar` unificado, `TtsPlayButton`, `chat_doc_language_chip` único e guarda estática `NoHardcodedLanguageLiteralTest`.

Ambas tocavam em `LexiCageDatabase` (`version = 11`) e nas telas `AjustesScreen`, `ConversaScreen`, `WritingLabScreen`, `MainActivity`.

---

## 2. Decisões Arquiteturais

1. **Room `version = 13` e `MIGRATION_12_13` não-destrutiva:**
   - Preserva integralmente `11.json` (`MIGRATION_10_11` → `word_card_cache`) e `12.json` (`MIGRATION_11_12` → `practiceUses`/`lastPracticedAt` + `vocab_tetris_*`) da trilha `main`.
   - `MIGRATION_12_13` normaliza códigos ISO-2 legados para BCP-47 canônico (`it → it-IT`, `en → en-US`, `es → es-ES`, `fr → fr-FR`, `de → de-DE`, `ja → ja-JP`, `pt → pt-PT`, `ru → ru-RU`, `zh → zh-CN`, `nb`/`no → nb-NO`, `th → th-TH`) em `lemas`, `documentos`, `conversas` e `daily_retention_snapshots`.
   - Nas tabelas com chaves compostas ou PK por idioma (`word_card_cache`, `vocab_tetris_boards`, `vocab_tetris_word_progress`), a migração usa tabelas temporárias para consolidar chaves normalizadas preservando `updatedAt` mais recente, `MAX(uses)`, `MAX(lastPracticedAt)` e `'pt' → 'pt-BR'` em `nativeLanguageCode`, com **zero perda de dados** e **zero colisão UNIQUE**.
2. **`LanguageCatalog` único com 11 idiomas + BCP-47 customizado e zero padrão italiano:**
   - `LanguageCatalog` absorve `ru-RU`, `zh-CN`, `nb-NO`, `th-TH`, `supportsConjugationTable`, listas essenciais do Tetris (`essentialTetrisWordsFor`) e registro dinâmico de `CustomLanguageProfile`.
   - `LanguagePresetRegistry` delega 100% ao `LanguageCatalog` (sem defaults italianos).
   - `UserLanguageProfileRepository` inicia vazio (`addedLanguageCodes = emptyList()`, `activeLanguageCode = null`) e sincroniza bidirecionalmente com `StudyLanguageSettings`.
3. **UI Unificada sem `AppLanguage.IT`:**
   - `AjustesScreen` adota o hub de 6 categorias da `main`; `SettingsCategory.LANGUAGES` expõe `StudyLanguagesManagerCard` (com aviso fixo `study_native_language_notice` em `pt-BR`) + `StudyTargetLanguageSelectorCard` (`study_language_selector_card`), removendo `UiLanguageSelectorCard` (`AppLanguage.IT`).
   - `TargetLanguageEmptyState` de Léxico/Conversa navega direto para `SettingsCategory.LANGUAGES`, e `"Alterar"` de `WritingLabScreen` navega direto para `SettingsCategory.PRACTICE`.
4. **Serviços `e49..e52` parametrizados:**
   - `WordCardEnrichmentService`, `VocabTetrisEngine`, `VocabTetrisRepository`, `ExternalLlmPromptBuilder`, `ExternalLlmSyncParser`, `ExternalLlmSyncManager` e `DigitalInkLanguageMapper` removem fallbacks implícitos `"it"`/`AppLanguage.IT` e normalizam códigos via `LanguageCatalog`.

---

## 3. Plano de Reversão

- Branch isolada `e53-unificacao-idioma-p0` na worktree `../lexicage-e49` (sem alterar `main` nem arquivos `BUR-14`).
- Downgrade/rollback de código imutável via `e52.1-estabilizacao-fechada` ou `e49.1-idioma-p0-fechada`.
- `MIGRATION_12_13` não apaga linhas nem remove colunas/tabelas.
