# ADR 0038 — Idioma Nativo `pt-BR` Fixo, Idioma-Alvo Configurável (`LanguageCatalog`) e Correções P0 de Flashcards & Chat (`E49`)

- **Data:** 02/12/2026
- **Status:** Aceito e Implementado (`e49-idioma-p0-fechada`, worktree isolado `../lexicage-e49`, branch `e49-idioma-p0`)
- **Etapa / Requisitos:** `E49` (`RF-120`..`RF-131`, `RNF-43`..`RNF-45`)
- **Contexto:** Relatório de Auditoria A1 + `/discover` (Decisões `D1–D6 = A`)

---

## 1. Contexto

A auditoria A1 em toda a base revelou `489` ocorrências de literais/defaults de idioma italiano distribuídas em `72` arquivos de `app/src/main` (entidades Room com `= "it"`, `StudyLanguage.fromCode` com fallback `?: ITALIAN`, branch exclusivo `if (preset.isoCode == "it")` no `ContextPackBuilder`, `AppLanguage.IT`/`itStrings` em `I18n.kt`, `SpeechManager` iniciando em `"it-IT"`, seed automático de `"Il Gattopardo"`, além de bugs P0 nos flashcards e duplicação de chip/pílula do documento ativo no Chat).

Simultaneamente, há trabalho paralelo não commitado na pasta principal (`app/src/main/cpp/*`, `NativeLlmManager.kt`, `GgufInferenceEngine.kt`, `PiperModelDownloadWorker.kt`, `VoiceSettingsCards.kt`, `NativeLlmCatalogCard.kt`, `gradle/libs.versions.toml` e rascunho `v2.6.0`).

---

## 2. Decisões Arquiteturais (`D1`–`D6`)

1. **`D1` — Isolamento em `git worktree` (`../lexicage-e49`, branch `e49-idioma-p0`):**
   - Toda a implementação da `E49` roda no worktree limpo derivado de `0e0eb89` (`e48-fechada`), sem tocar nos arquivos paralelos nem em `local.properties` do workspace principal.
2. **`D2` — Proteção de arquivos paralelos & `BUR-14`:**
   - `VoiceSettingsCards.kt`, `NativeLlmCatalogCard.kt`, `PiperModelDownloadWorker.kt` e `README.md` não são editados na `E49`. A integração com Piper usa camada nova (`PiperVoiceResolver`) em `core/tts` + allowlist explícita em `NoHardcodedLanguageLiteralTest`, registrada em [docs/05-buracos.md](../05-buracos.md) (`BUR-14`).
3. **`D3` — `LanguageCatalog` único & BCP-47 canônico + migração Room `v10 → v11`:**
   - Unificar `StudyLanguage`, `LanguagePresetRegistry` e `WorldLanguage` sob `LanguageCatalog` (única fonte da verdade com código BCP-47 `it-IT`, `en-US`, `es-ES`, `fr-FR`, `de-DE`, `ja-JP`, `pt-PT` — nunca `pt-BR` como alvo já que `NativeLanguage = "pt-BR"` é fixo — com nome pt-BR, bandeira, `Locale`, voz Piper recomendada e tag OCR).
   - `StudyLanguageSettings` em DataStore armazena `targetLanguage: String?` (`null` por padrão em instalação limpa).
   - Migration aditiva Room `10 → 11` normaliza códigos legados de 2 letras (`"it" → "it-IT"`, `"en" → "en-US"`, etc.) em `lemas`, `documentos`, `conversas` e `daily_retention_snapshots` **sem apagar nenhum dado**. Na inicialização pós-upgrade, se `targetLanguage` ainda não existir no DataStore e houver dados no Room, infere automaticamente o idioma mais frequente; sem dados, mantém `null` (disparando estado vazio editorial A3).
4. **`D4` — Plugins curados de italiano:**
   - Remover qualquer string de UI em italiano e mover textos/amostras curadas para `LanguageCatalog`. Plugins/acervos exclusivos de italiano ficam ocultos/indisponíveis quando `targetLanguage != "it-IT"`, enquanto workspaces gerativos (`StorieFilosofia`, `Imitazione`, `Shadowing`, `Dialoghi`, `Storyteller`, `Roleplay`) funcionam genericamente no idioma-alvo ativo.
5. **`D5` — `NativeLanguage = "pt-BR"` fixo & `res/values/strings.xml`:**
   - Remover `AppLanguage.IT`, o mapa `itStrings` de `I18n.kt` e o seletor de idioma da interface em Ajustes. Textos de UI novos/alterados vão para `res/values/strings.xml` (`pt-BR`) com placeholders (`%1$s`) alimentados por `LanguageCatalog.nameOf(targetLanguage)`.
6. **`D6` / Parte B — Correções P0 de Flashcards & Chat:**
   - `FSRSFlashcardsWorkspace`: corrigir filtro `"Revisão Devida"` de `it.reps in 1..2` para `dueAt <= now` com contador `1/N` consistente; remover pílula de estabilidade da frente do card (mantida só na gaveta de Parâmetros); implementar `FSRS.previewIntervals(card, now): Map<FSRSRating, Duration>` puro; fluxo `"Mostrar resposta"` → `SrsRatingBar` único (`1·Repetir`, `2·Difícil`, `3·Bom`, `4·Fácil` com intervalo previsto) reutilizado em `FSRSFlashcardsWorkspace`, `QuickReviewBanner` (com etapa prévia `"Ver resposta"`) e `post_turn_srs_card`.
   - Criar `TtsPlayButton` reutilizável (`>= 48dp`, `intentPrefetch`) na frente (modo Normal), verso e frase de exemplo usando `Locale` de `LanguageCatalog`.
   - Chat: consolidar indicador do documento ativo em `chat_doc_language_chip` no topo (com `"Pausar turno"` movido para o menu do chip) e remover `chat_active_document_pill`.
7. **Impacto controlado em testes legados:**
   - Suites Compose/Unit pré-existentes que assumiam `"it"` sem configurar idioma-alvo, clicavam em `ui_lang_btn_it`, liam `chat_active_document_pill` ou esperavam `3` botões diretos no `QuickReviewBanner` serão atualizadas sob este ADR mantendo 100% da cobertura funcional e sem relaxar asserções.

---

## 3. Plano de Reversão

- Trabalho 100% isolado na branch `e49-idioma-p0` (`../lexicage-e49`), sem alterar `main`.
- Migração Room `10 → 11` realiza apenas normalização não-destrutiva de códigos ISO-2 → BCP-47 (`UPDATE ... WHERE language = 'it'`), preservando todos os registros e permitindo rollback completo via `git worktree remove` + exportação/restauração JSON pré-existente em Ajustes.
