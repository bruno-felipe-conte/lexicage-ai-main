# Plano de Execução `/plan` — Etapa E49 (Partes A + B)

- **Branch / Worktree:** `e49-idioma-p0` em `c:\Users\bruno\Downloads\lexicage-e49` (base `0e0eb89` / `e48-fechada`)
- **Requisitos:** `RF-120`..`RF-131`, `RNF-43`..`RNF-45`
- **ADR:** [ADR 0038](adr/0038-idioma-nativo-ptbr-alvo-configuravel-e-p0-flashcards-chat.md)
- **Status:** Aguardando `"aprovado"` para iniciar `/build`

---

## 1. Arquitetura Modular & Contratos

### Módulos e Fachadas
- **Novo núcleo de idiomas (`app/src/main/java/com/example/core/language/`):**
  - `LanguageCatalog.kt`: fonte única da verdade (`bcp47Code`, `isoCode`, `namePtBr`, `flagEmoji`, `ttsLocale`, `sttLocaleTag`, `ocrTag`, `recommendedPiperSpecId`, `stopwords`, `sampleLiterature`, `trivialWords`, regras fonéticas/ortográficas opcionais).
  - `NativeLanguage.kt`: constante fixa `CODE = "pt-BR"`, `DISPLAY_NAME_PT = "português brasileiro"`.
  - `StudyLanguageSettings.kt`: DataStore Preferences (`study_target_language`, `String?`, default `null`), expondo `targetLanguageFlow: Flow<String?>`, `setTargetLanguage(bcp47: String?)` (com validação estrita contra `LanguageCatalog` e rejeição/sanitização segura) e `inferAndPersistIfUnset(mostFrequentLanguage: String?)`.
- **Camada TTS sem tocar em arquivo paralelo (`app/src/main/java/com/example/core/tts/`):**
  - `PiperVoiceResolver.kt`: resolve o `PiperModelSpec?` apenas para o idioma-alvo ativo e encaminha fallback automático para `SystemTtsEngine` no `Locale` do `LanguageCatalog` quando não houver pacote Piper instalado (preservando `PiperModelDownloadWorker.kt` intacto — `BUR-14`).
- **Componentes reutilizáveis de UI (`app/src/main/java/com/example/ui/components/`):**
  - `SrsRatingBar.kt`: barra única de avaliação FSRS (`1·Repetir`, `2·Difícil`, `3·Bom`, `4·Fácil`) com intervalos previstos vindos de `FSRS.previewIntervals(card, now)`, `1`-Protagonista (`3·Bom` ou `actionEmphasis` consistente), `>= 48.dp` de alvo de toque, tokens do Atelier Editorial (`shape` e `colors.*`) e `tnum`.
  - `TtsPlayButton.kt`: botão reutilizável 🔊 com `Modifier.intentPrefetch`, alvo `>= 48.dp` (escala visual calma interna) e resolução de `Locale` via idioma-alvo.

### Slots Previstos para Próximas Etapas (`E50` e `E51`)
- **`E50` (`Parte C — P1`):**
  - `FSRS.kt` + `FSRSFlashcardsWorkspace.kt`: slot de *snapshot/undo* em memória (`LastReviewSnapshot`) compatível com `OptimisticQueueController`, metas diárias/limites em DataStore e `ContextPackBuilder` com placeholders extras (`correctionRigor`, `replyLength`, `manualCefrLevel`, `sessionMode`, `targetLemmasOfDay`).
  - `SrsRatingBar`: mantém assinatura retrocompatível aceitando opcionalmente `onUndo` ou callbacks da `"Sessão do dia"`.
- **`E51` (`Parte D — P2`):**
  - `LanguageCatalog`: já expõe `sttLocaleTag` para shadowing genérico (`D1`) e filtro `language` nas DAOs para busca FTS de mensagens (`D2`) + export/import CSV com coluna `language` (`D3`).

---

## 2. Segurança & Integridade de Dados (STRIDE / OWASP MASVS)

| Ameaça / Risco | Mitigação na E49 |
| :--- | :--- |
| **Tampering / Prompt Injection via código de idioma** | `StudyLanguageSettings` e importação de documentos aceitam apenas códigos válidos presentes em `LanguageCatalog` (ou BCP-47 normalizado contra whitelist); nunca interpolar entrada livre do usuário em `{targetLanguageName}`/`{targetLanguageCode}`. |
| **Perda de dados em atualização (`v10 → v11`)** | Migration Room estritamente não-destrutiva: normaliza códigos antigos ISO-2 → BCP-47 (`'it' → 'it-IT'`, etc.) mantendo todos os registros e progresso FSRS; se já existirem dados sem `StudyLanguageSettings` gravado, infere automaticamente o idioma mais frequente. |
| **Vazamento em Session Replay / Rede insegura** | Preservar `Modifier.lexiClarityMask()` em campos de entrada e rascunhos; preservar validação `https://` na borda; nenhum segredo em código ou logs. |
| **Bloqueio / Estado inconsistente no Chat sem idioma** | Enquanto `targetLanguage == null`, botão enviar e gravação ficam desabilitados com estado vazio editorial clicável para Ajustes → Idioma de estudo. |

---

## 3. Tabela das 5 Fronteiras (Escritas/Migrações Críticas)

| Operação | Leitura | Tempo | Estado | Módulo | Ciclo |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Gravação `StudyLanguageSettings` | `targetLanguageFlow` (DataStore) | `Dispatchers.IO` assíncrono | `String?` (`null` ou BCP-47 válido) | `core/language` | `emit` reativo filtra DAOs + prompts |
| Migration Room `10 → 11` | Tabelas `lemas`, `documentos`, `conversas`, `daily_retention_snapshots` | Na abertura do Room DB (única vez) | `UPDATE ... SET language = ...` aditivo | `data/local` | Inferência única após abertura caso DataStore vazio |
| `FSRS.previewIntervals` | `FSRSCard`, `now` | Síncrono em composição (`remember`) `< 1ms` | **Zero escrita** (função pura) | `flashcards` | Alimenta `SrsRatingBar` |

---

## 4. Decomposição em Tarefas Atômicas (1 Commit = 1 Entrega)

1. **`feat(e49): criar LanguageCatalog, NativeLanguage pt-BR, StudyLanguageSettings DataStore e PiperVoiceResolver`**
   - Arquivos: `core/language/*`, `core/tts/PiperVoiceResolver.kt`.
   - Verificação: compilação + unit test `LanguageCatalog` e `StudyLanguageSettings` (default `null`, persistência Flow, rejeição de código inválido).
2. **`feat(e49): remover defaults 'it' no Room, adicionar filtros por idioma nos DAOs e migração v10->v11 com inferência`**
   - Arquivos: `Lema.kt`, `Documento.kt`, `ChatEntities.kt`, `SpacedRepetitionEntities.kt`, `LemaComVariacoes.kt`, `Lemma.kt`, `LemaDao.kt`, `DocumentoDao.kt`, `ChatDao.kt`, `LexiCageDatabase.kt`, `schemas/11.json`, repositórios (`VocabularyRepository`, `ChatRepository`).
   - Verificação: teste de migração `10 → 11` preservando registros e inferindo `it-IT`; isolamento por idioma ao trocar para `en-US`.
3. **`feat(e49): parametrizar prompts LLM, parsers, TextAnalyzer, TTS/STT/OCR e remover seed automático`**
   - Arquivos: `ContextPackBuilder.kt`, `LLMManager.kt`, `LemmaTranslationEnricher.kt`, `TutorTurnParser.kt`, `TextAnalyzer.kt`, `WordCounter.kt`, `LanguageDetector.kt`, `TtsModels.kt`, `HybridTtsRouter.kt`, `TtsSettingsRepository.kt`, `TtsAudioCache.kt`, `SpeechManager.kt`, `VoiceConversationManager.kt`, `VoiceToTextLemmaService.kt`, `ImitazioneSpeechService.kt`, `PhoneticComparisonEngine.kt`, `OfflineDigitalInkOcrService.kt`, `StoriaRepository.kt`, `WritingLabViewModel.kt`.
   - Verificação: unit tests comprovando prompts em inglês (`en-US`) e explicações/traduções em `pt-BR`, e TTS/STT/OCR recebendo Locale correto.
4. **`feat(e49): remover AppLanguage.IT, migrar textos para res/values/strings.xml e criar seção Idioma de estudo + estados vazios`**
   - Arquivos: `res/values/strings.xml`, `I18n.kt`, `UiPreferencesRepository.kt`, `BaseViewModel.kt`, `MainActivity.kt`, `AjustesScreen.kt`, `AdvancedSettingsScreen.kt`, `LexiTopBar.kt`, `LexiNavigationDrawer.kt`, `LexicoScreen.kt`, `WritingLabScreen.kt`, `DrawingCanvas.kt`, `PalaceContent.kt`, `AddContentSheetDialog.kt`, `DailyJourneyRecommender.kt`, `StudyIntentGrouping.kt`, `VoiceLemmaDictationCard.kt`, `VocabularyProgressDashboard.kt`, `TopLanguagesSelectorCard.kt`, `LexiDesignComponents.kt`, `LexiProviderSelector.kt`, `LexiCoreBridge.kt`.
   - Verificação: instalação limpa sem idioma-alvo renderiza estado vazio claro + CTA para Ajustes; Ajustes mostra idioma nativo fixo `pt-BR` e seletor do `LanguageCatalog`.
5. **`feat(e49): harmonizar plugins curados de italiano via LanguageCatalog e remover UI em italiano nos workspaces`**
   - Arquivos: `PluginManager.kt`, `PluginModels.kt`, `PluginRegistry.kt`, `PluginStoreScreen.kt`, `BilingualStoryModels.kt`, `DialoghiContextualWorkspace.kt`, `GradedStorytellerWorkspace.kt`, `ImitazioneShadowingWorkspace.kt`, `ItalianArticleReaderWorkspace.kt`, `ShadowingProsodyLabWorkspace.kt`, `SocraticCageRoleplayWorkspace.kt`, `StorieFilosofiaWorkspace.kt`, `VocabolarioExplorerWorkspace.kt`.
   - Verificação: com `en-US`, nenhum acervo/texto exclusivo de italiano aparece; modo Reverso pergunta `"Como se diz este termo em inglês?"`.
6. **`feat(e49): implementar FSRS.previewIntervals, SrsRatingBar, TtsPlayButton e correções P0 em Flashcards e QuickReviewBanner`**
   - Arquivos: `FSRS.kt`, `ui/components/SrsRatingBar.kt`, `ui/components/TtsPlayButton.kt`, `FSRSFlashcardsWorkspace.kt`, `QuickReviewBanner.kt`, `LexicoScreen.kt`.
   - Verificação: `"Revisão Devida"` filtra só `dueAt <= now`; frente sem pílula FSRS; `"Mostrar resposta"`/`"Ver resposta"` revelam `SrsRatingBar` de 4 botões com intervalo; 🔊 na frente (Normal), verso e frase de exemplo.
7. **`feat(e49): consolidar documento ativo em chat_doc_language_chip e remover chat_active_document_pill`**
   - Arquivos: `ConversaScreen.kt` (também adotando `SrsRatingBar` em `post_turn_srs_card`).
   - Verificação: único indicador de documento no topo (`chat_doc_language_chip`), `"Pausar turno"` no menu do chip e `chat_active_document_pill` inexistente.
8. **`test(e49): adicionar NoHardcodedLanguageLiteralTest, testes de migração/inglês/instalação limpa/P0 e atualizar suítes legadas`**
   - Arquivos: novas suítes `NoHardcodedLanguageLiteralTest.kt`, `LanguageMigrationAndP0E49Test.kt` e atualização controlada dos testes legados que esperavam `"it"` padrão, `ui_lang_btn_it`, `chat_active_document_pill` ou 3 botões no `QuickReviewBanner`.
   - Verificação: `bash scripts/check_design.sh` = `0`, `./gradlew :app:compileDebugKotlin` e `./gradlew :app:testDebugUnitTest` 100% verdes.

---

## 5. Critérios Objetivos de Saída (Portão para `/check`)

1. `NoHardcodedLanguageLiteralTest` passa com `0` violações fora de `LanguageCatalog`, migrations históricas, testes explícitos e allowlist `BUR-14`.
2. Instalação limpa (`targetLanguage == null`): estados vazios editoriais em Conversa, Léxico e Flashcards; envio bloqueado no Chat; importação pede escolha/confirmação de idioma.
3. Escolher `en-US` em Ajustes: prompts, Reverso, TTS/STT/OCR usam inglês/pt-BR e nenhum dado italiano vaza nas listas.
4. Migração de banco legado com registros `"it"`: `targetLanguage` inferido como `"it-IT"`, `0` dados apagados.
5. Parte B completa (`B1`–`B8`) validada em `FSRSFlashcardsWorkspace`, `QuickReviewBanner` e `ConversaScreen`.
6. `bash scripts/check_design.sh = 0`, `./gradlew :app:compileDebugKotlin` OK e `./gradlew :app:testDebugUnitTest` 100% verde no worktree `../lexicage-e49`.
7. Pasta principal `c:\Users\bruno\Downloads\lexicage-ai (1)` 100% intocada.
