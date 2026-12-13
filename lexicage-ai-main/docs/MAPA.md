# Mapa de Conexões do Projeto (`LexiCage AI`)

> **Fonte estruturada:** [`docs/mapa.json`](mapa.json) · **Verificador:** [`scripts/verificar-mapa.js`](../scripts/verificar-mapa.js) (`npm run mapa:check` ou `node scripts/verificar-mapa.js`).
> Antes de alterar funções estruturais, consulte os nós e conexões afetados abaixo; após alterar arquivos mapeados, atualize `docs/MAPA.md` e `docs/mapa.json` e execute a verificação.

## Nós Arquiteturais Principais

| Nó | Camada | Arquivo | Responsabilidade |
| :--- | :---: | :--- | :--- |
| `MainActivity` | `ui` | [`app/src/main/java/com/example/MainActivity.kt`](../app/src/main/java/com/example/MainActivity.kt) | Host Activity, navegação principal, `testTagsAsResourceId`, permissões SAF/áudio, deep-links e ciclo de memória |
| `DiagnosticsInitializer` | `startup` | [`app/src/main/java/com/example/startup/DiagnosticsInitializer.kt`](../app/src/main/java/com/example/startup/DiagnosticsInitializer.kt) | Inicializador App Startup de observabilidade (`AppErrorReporter` + `AppMetricsTracker`) |
| `I18nInitializer` | `startup` | [`app/src/main/java/com/example/startup/I18nInitializer.kt`](../app/src/main/java/com/example/startup/I18nInitializer.kt) | Inicializador App Startup de recursos `I18n` pt-BR |
| `ClarityInitializer` | `startup` | [`app/src/main/java/com/example/startup/ClarityInitializer.kt`](../app/src/main/java/com/example/startup/ClarityInitializer.kt) | Inicializador App Startup de telemetria opt-in Clarity (após diagnóstico) |
| `BaselineProfileGenerator` | `baselineprofile` | [`baselineprofile/src/main/java/com/example/baselineprofile/BaselineProfileGenerator.kt`](../baselineprofile/src/main/java/com/example/baselineprofile/BaselineProfileGenerator.kt) | Macrobenchmark generator para Baseline Profile em dispositivos API 28+ |
| `BaseViewModel` | `ui` | [`app/src/main/java/com/example/ui/BaseViewModel.kt`](../app/src/main/java/com/example/ui/BaseViewModel.kt) | Estado global do app, fluxos Chat/Léxico/Idiomas/FSRS, anexos múltiplos e guarda de idioma |
| `ConversaScreen` | `ui` | [`app/src/main/java/com/example/ui/ConversaScreen.kt`](../app/src/main/java/com/example/ui/ConversaScreen.kt) | Orquestrador da aba Conversa: estado de painéis (`ChatActiveOverlay`, 1 por vez), foco IME, Tetris de vocabulário, destaque Karaoke sincronizado ao TTS e montagem de composer, lista e overlays |
| `ConversaComposer` | `ui` | [`app/src/main/java/com/example/ui/ConversaComposer.kt`](../app/src/main/java/com/example/ui/ConversaComposer.kt) | Composer em 2 andares (`ChatInputBar`), menções `@`, sugestões iniciais, metas diárias e card SRS pós-turno |
| `ConversaMessageList` | `ui` | [`app/src/main/java/com/example/ui/ConversaMessageList.kt`](../app/src/main/java/com/example/ui/ConversaMessageList.kt) | Timeline de mensagens (`ChatMessageList`), 1ª linha de reformulação natural, WordDrop em todas as palavras, áudio e tradução animada por frase, menu `⋯` enxuto no rodapé e destaque palavra-a-palavra (Karaoke) |
| `ConversaOverlays` | `ui` | [`app/src/main/java/com/example/ui/ConversaOverlays.kt`](../app/src/main/java/com/example/ui/ConversaOverlays.kt) | Cabeçalho compacto, sheet de sessão, dicas de resposta, balão-gota de palavra, edição/reenvio e modal de idioma do documento |
| `LexicoScreen` | `ui` | [`app/src/main/java/com/example/ui/LexicoScreen.kt`](../app/src/main/java/com/example/ui/LexicoScreen.kt) | Léxico por idioma, fila otimista de revisão rápida e acesso ao Palácio |
| `AjustesScreen` | `ui` | [`app/src/main/java/com/example/ui/AjustesScreen.kt`](../app/src/main/java/com/example/ui/AjustesScreen.kt) | Ajustes categorizados (Aparência com toggle Karaoke, IA, Idiomas, Voz neural gratuita, Backup, Diagnóstico) |
| `WritingLabScreen` | `ui` | [`app/src/main/java/com/example/ui/screens/WritingLabScreen.kt`](../app/src/main/java/com/example/ui/screens/WritingLabScreen.kt) | Laboratório de escrita manuscrita e ditado por idioma |
| `WritingLabViewModel` | `ui` | [`app/src/main/java/com/example/ui/screens/WritingLabViewModel.kt`](../app/src/main/java/com/example/ui/screens/WritingLabViewModel.kt) | Estado de canvas, OCR Digital Ink/Gemini e análise gramatical |
| `InkExport` | `core` | [`app/src/main/java/com/example/core/ocr/InkExport.kt`](../app/src/main/java/com/example/core/ocr/InkExport.kt) | Exportador offscreen preto-no-branco dos traços do canvas para OCR |
| `LanguageCatalog` | `core` | [`app/src/main/java/com/example/core/language/LanguageCatalog.kt`](../app/src/main/java/com/example/core/language/LanguageCatalog.kt) | Fonte única da verdade para idiomas, BCP-47, seeds e regras |
| `PtBrPhoneticFallback` | `core` | [`app/src/main/java/com/example/core/language/PtBrPhoneticFallback.kt`](../app/src/main/java/com/example/core/language/PtBrPhoneticFallback.kt) | Estimador determinístico de pronúncia PT-BR silabada, transliteração e regras fonéticas especializadas por idioma para todos os 11 idiomas de estudo |
| `WordDropPopover` | `ui` | [`app/src/main/java/com/example/ui/components/WordDropPopover.kt`](../app/src/main/java/com/example/ui/components/WordDropPopover.kt) | Balão-gota ancorado *Liquid Glass* para consulta rápida de palavra no Chat |
| `LexiLanguageDrawerSelector` | `ui` | [`app/src/main/java/com/example/ui/components/LexiLanguageDrawerSelector.kt`](../app/src/main/java/com/example/ui/components/LexiLanguageDrawerSelector.kt) | Gaveta expansível inline reutilizável para seleção de idiomas (>= 48dp) |
| `VocabTetrisGameBoyPanel` | `ui` | [`app/src/main/java/com/example/ui/conversa/VocabTetrisGameBoyPanel.kt`](../app/src/main/java/com/example/ui/conversa/VocabTetrisGameBoyPanel.kt) | Mini-Tetris, folha expandida e silhuetas contínuas unificadas por `pieceId` |
| `TetrisGravitySensor` | `ui` | [`app/src/main/java/com/example/ui/conversa/TetrisGravitySensor.kt`](../app/src/main/java/com/example/ui/conversa/TetrisGravitySensor.kt) | Adapter lifecycle-safe de gravidade real (`TYPE_GRAVITY` / `ACCELEROMETER`) sem recomposição |
| `VocabTetrisLiquidPhysics` | `ui` | [`app/src/main/java/com/example/ui/conversa/VocabTetrisLiquidPhysics.kt`](../app/src/main/java/com/example/ui/conversa/VocabTetrisLiquidPhysics.kt) | Física de líquido (*slosh*), projeção de tela por rotação e conservação de área por peça |
| `VocabTetrisEngine` | `data` | [`app/src/main/java/com/example/data/tetris/VocabTetrisEngine.kt`](../app/src/main/java/com/example/data/tetris/VocabTetrisEngine.kt) | Gerador backtracking sem buracos, gravidade por coluna e estágios `0..12` |
| `StudyLanguageSettings` | `core` | [`app/src/main/java/com/example/core/language/StudyLanguageSettings.kt`](../app/src/main/java/com/example/core/language/StudyLanguageSettings.kt) | Persistência reativa do idioma-alvo ativo (DataStore/Prefs) |
| `StudyPreferencesRepository` | `core` | [`app/src/main/java/com/example/core/study/StudyPreferencesRepository.kt`](../app/src/main/java/com/example/core/study/StudyPreferencesRepository.kt) | Preferências de estudo (rigor, CEFR, retenção FSRS, Quiet Hours) |
| `DailySessionRepository` | `core` | [`app/src/main/java/com/example/core/study/DailySessionRepository.kt`](../app/src/main/java/com/example/core/study/DailySessionRepository.kt) | Progresso diário por idioma ativo |
| `DailyReviewReminderWorker` | `core` | [`app/src/main/java/com/example/core/study/DailyReviewReminderWorker.kt`](../app/src/main/java/com/example/core/study/DailyReviewReminderWorker.kt) | Agendador e worker único de lembrete diário por idioma ativo |
| `HybridTtsRouter` | `tts` | [`app/src/main/java/com/example/core/tts/HybridTtsRouter.kt`](../app/src/main/java/com/example/core/tts/HybridTtsRouter.kt) | Roteador TTS Cache LRU -> Online (padrão `EDGE_FREE` com `WordBoundary`) -> Piper Offline -> SystemTTS com sincronia Karaoke |
| `TtsModels` | `tts` | [`app/src/main/java/com/example/core/tts/TtsModels.kt`](../app/src/main/java/com/example/core/tts/TtsModels.kt) | Catálogo de vozes online (30 vozes `EDGE_FREE` pt-BR nexomente + 11 idiomas), `SpokenWordTiming`/`SpokenWordHighlight` e specs Piper |
| `TtsDiskCache` | `tts` | [`app/src/main/java/com/example/core/tts/TtsDiskCache.kt`](../app/src/main/java/com/example/core/tts/TtsDiskCache.kt) | Cache LRU chaveado por provedor, voz, velocidade, locale e estilo |
| `OnlineTtsEngine` | `tts` | [`app/src/main/java/com/example/core/tts/engines/OnlineTtsEngine.kt`](../app/src/main/java/com/example/core/tts/engines/OnlineTtsEngine.kt) | Motor TTS remoto via Edge Neural WebSocket gratuito (`Sec-MS-GEC v2`), proxy unificado ou Gemini direto |
| `EdgeNeuralTtsClient` | `tts` | [`app/src/main/java/com/example/core/tts/engines/EdgeNeuralTtsClient.kt`](../app/src/main/java/com/example/core/tts/engines/EdgeNeuralTtsClient.kt) | Cliente WebSocket Microsoft Edge Neural TTS gratuito com token `Sec-MS-GEC v2`, retry clock-skew 403, MP3 24kHz e eventos `WordBoundary` |
| `PiperOfflineEngine` | `tts` | [`app/src/main/java/com/example/core/tts/engines/PiperOfflineEngine.kt`](../app/src/main/java/com/example/core/tts/engines/PiperOfflineEngine.kt) | Motor TTS offline Sherpa-ONNX com carga sob demanda |
| `PiperModelDownloadWorker` | `tts` | [`app/src/main/java/com/example/core/tts/download/PiperModelDownloadWorker.kt`](../app/src/main/java/com/example/core/tts/download/PiperModelDownloadWorker.kt) | Worker foreground com retomada HTTP 206 para modelos Piper |
| `LLMManager` | `llm` | [`app/src/main/java/com/example/data/llm/LLMManager.kt`](../app/src/main/java/com/example/data/llm/LLMManager.kt) | Orquestrador de turnos em 2 fases, OCR, enriquecimento e análise |
| `LlmBackendArchitecture` | `llm` | [`app/src/main/java/com/example/data/llm/LlmBackendArchitecture.kt`](../app/src/main/java/com/example/data/llm/LlmBackendArchitecture.kt) | Backends Gemini, OpenAI-compat, Ollama, NATIVE, CircuitBreaker e FallbackChain |
| `ContextPackBuilder` | `llm` | [`app/src/main/java/com/example/data/llm/ContextPackBuilder.kt`](../app/src/main/java/com/example/data/llm/ContextPackBuilder.kt) | Montagem de prompts enxutos e estruturados por idioma e orçamento |
| `NativeLlmManager` | `llm` | [`app/src/main/java/com/example/data/llm/NativeLlmManager.kt`](../app/src/main/java/com/example/data/llm/NativeLlmManager.kt) | Gerenciador de modelos offline LiteRT-LM e GGUF |
| `GgufInferenceEngine` | `llm` | [`app/src/main/java/com/example/data/llm/GgufInferenceEngine.kt`](../app/src/main/java/com/example/data/llm/GgufInferenceEngine.kt) | Bridge Kotlin para streaming GGUF via JNI |
| `LlamaAndroidJni` | `native` | [`app/src/main/cpp/llama_android_jni.cpp`](../app/src/main/cpp/llama_android_jni.cpp) | Runtime nativo llama.cpp em C++ com guarda `n_ctx` e UTF-8 |
| `ApiHealthDiagnostic` | `security` | [`app/src/main/java/com/example/data/diagnostics/ApiHealthDiagnostic.kt`](../app/src/main/java/com/example/data/diagnostics/ApiHealthDiagnostic.kt) | Diagnóstico ativo de conectividade, cotas e endpoints LLM |
| `SensitiveDataRedactor` | `security` | [`app/src/main/java/com/example/data/diagnostics/SensitiveDataRedactor.kt`](../app/src/main/java/com/example/data/diagnostics/SensitiveDataRedactor.kt) | Redator central de chaves de API e tokens em logs/diagnósticos |
| `SecretCipher` | `security` | [`app/src/main/java/com/example/data/security/SecretCipher.kt`](../app/src/main/java/com/example/data/security/SecretCipher.kt) | Criptografia AES-256-GCM fail-closed com AndroidKeyStore |
| `LexiCageDatabase` | `data` | [`app/src/main/java/com/example/data/local/LexiCageDatabase.kt`](../app/src/main/java/com/example/data/local/LexiCageDatabase.kt) | Banco Room v18 e migrations aditivas `v1..v18` |
| `ChatDao` | `data` | [`app/src/main/java/com/example/data/local/ChatDao.kt`](../app/src/main/java/com/example/data/local/ChatDao.kt) | DAOs Room para Conversa, Mensagem FTS4, Lema, Documento e Logs |
| `ChatRepository` | `data` | [`app/src/main/java/com/example/data/ChatRepository.kt`](../app/src/main/java/com/example/data/ChatRepository.kt) | Fluxo conversacional, anexos N:N multi-documento, FTS4 e triggers SRS |
| `ChatIntentDetector` | `data` | [`app/src/main/java/com/example/data/intent/ChatIntentDetector.kt`](../app/src/main/java/com/example/data/intent/ChatIntentDetector.kt) | Classificador offline de intenções no chat para abrir plugins com payload |
| `DocumentContextRetriever` | `data` | [`app/src/main/java/com/example/data/document/DocumentContextRetriever.kt`](../app/src/main/java/com/example/data/document/DocumentContextRetriever.kt) | Recuperação FTS4 e orçamento de contexto para um ou múltiplos documentos por chat |
| `VocabularyRepository` | `data` | [`app/src/main/java/com/example/data/VocabularyRepository.kt`](../app/src/main/java/com/example/data/VocabularyRepository.kt) | Gerência de lemas, ingestão com guarda `extractToLexicon`, revisões FSRS e Palácio |
| `LocalBackupManager` | `data` | [`app/src/main/java/com/example/data/backup/LocalBackupManager.kt`](../app/src/main/java/com/example/data/backup/LocalBackupManager.kt) | Exportação e restauração SAF merge-only de todo o acervo |
| `ExternalLlmSyncParser` | `data` | [`app/src/main/java/com/example/data/sync/ExternalLlmSyncParser.kt`](../app/src/main/java/com/example/data/sync/ExternalLlmSyncParser.kt) | Parser e validação de borda para sessões `lexicage_sync_v1` |
| `ExternalLlmSyncManager` | `data` | [`app/src/main/java/com/example/data/sync/ExternalLlmSyncManager.kt`](../app/src/main/java/com/example/data/sync/ExternalLlmSyncManager.kt) | Dry-run e commit transacional de sessões externas |
| `PluginRegistry` | `plugins` | [`app/src/main/java/com/example/data/PluginRegistry.kt`](../app/src/main/java/com/example/data/PluginRegistry.kt) | Registro, estado e segredos de plugins e conectores |
| `LexiCoreBridge` | `plugins` | [`app/src/main/java/com/example/data/LexiCoreBridge.kt`](../app/src/main/java/com/example/data/LexiCoreBridge.kt) | Contrato desacoplado entre núcleo do app e workspaces de plugins |
| `FlashcardAdaptiveEngine` | `flashcards` | [`app/src/main/java/com/example/flashcards/FlashcardAdaptiveEngine.kt`](../app/src/main/java/com/example/flashcards/FlashcardAdaptiveEngine.kt) | Regras adaptativas FSRS, ortografia, fuso local e estatísticas |
| `VoiceConversationManager` | `speech` | [`app/src/main/java/com/example/speech/VoiceConversationManager.kt`](../app/src/main/java/com/example/speech/VoiceConversationManager.kt) | Captura STT contínua hands-free e interação TTS |
| `ShadowingEvaluator` | `speech` | [`app/src/main/java/com/example/speech/ShadowingEvaluator.kt`](../app/src/main/java/com/example/speech/ShadowingEvaluator.kt) | Avaliador DP de shadowing e WER/CER multilíngue |
| `LexiDueCardsWidgetProvider` | `widget` | [`app/src/main/java/com/example/widget/LexiDueCardsWidgetProvider.kt`](../app/src/main/java/com/example/widget/LexiDueCardsWidgetProvider.kt) | Widget nativo `RemoteViews` de cards vencidos por idioma ativo |
| `TtsProxyServer` | `backend` | [`server.py`](../server.py) | Servidor backend FastAPI (proxy TTS, Piper e utilitários) |

## Fluxo de Dependências & Impacto

```mermaid
flowchart LR
    MainActivity --> BaseViewModel
    MainActivity --> LexiLanguageDrawerSelector
    AjustesScreen --> LexiLanguageDrawerSelector
    ConversaScreen --> ConversaComposer
    ConversaScreen --> ConversaMessageList
    ConversaScreen --> ConversaOverlays
    ConversaOverlays --> LexiLanguageDrawerSelector
    ConversaOverlays --> WordDropPopover
    WritingLabViewModel --> VoiceConversationManager
    WritingLabScreen --> InkExport
    BaseViewModel --> ChatIntentDetector
    BaseViewModel --> ChatRepository
    BaseViewModel --> VocabularyRepository
    BaseViewModel --> StudyLanguageSettings
    BaseViewModel --> VocabTetrisEngine
    ConversaScreen --> VocabTetrisGameBoyPanel
    ConversaScreen --> TetrisGravitySensor
    TetrisGravitySensor --> VocabTetrisLiquidPhysics
    VocabTetrisGameBoyPanel --> VocabTetrisLiquidPhysics
    VocabTetrisGameBoyPanel --> VocabTetrisEngine
    ChatRepository --> DocumentContextRetriever
    ChatRepository --> LLMManager
    LLMManager --> LlmBackendArchitecture
    LlmBackendArchitecture --> NativeLlmManager
    NativeLlmManager --> GgufInferenceEngine
    GgufInferenceEngine --> LlamaAndroidJni
    HybridTtsRouter --> TtsDiskCache
    HybridTtsRouter --> OnlineTtsEngine
    HybridTtsRouter --> PiperOfflineEngine
    OnlineTtsEngine --> EdgeNeuralTtsClient
    EdgeNeuralTtsClient --> TtsModels
    OnlineTtsEngine --> TtsProxyServer
    LLMManager --> PtBrPhoneticFallback
    LexiDueCardsWidgetProvider --> LexiCageDatabase
    DailyReviewReminderWorker --> LexiCageDatabase
    PluginRegistry --> LexiCoreBridge
    ClarityInitializer --> DiagnosticsInitializer
    BaseViewModel -.-> PluginRegistry
```

## Símbolos da Conversa por Arquivo

A antiga `ConversaScreen.kt` monolítica foi dividida em quatro arquivos do pacote `com.example.ui`. Ao procurar um símbolo da aba Conversa, use a tabela abaixo (verificada por `grep` nas declarações atuais).

| Arquivo | Símbolos principais |
| :--- | :--- |
| [`ConversaScreen.kt`](../app/src/main/java/com/example/ui/ConversaScreen.kt) | `ConversaScreen`, `ChatActiveOverlay`, `LayoutCoordsRef`; integra Tetris (`rememberTetrisLiquidState`, `VocabTetrisMiniStrip`, `VocabTetrisExpandedSheet`) |
| [`ConversaComposer.kt`](../app/src/main/java/com/example/ui/ConversaComposer.kt) | `ChatInputBar`, `ChatComposerSendButton`, `ChatMentionSuggestions`, `ChatPostTurnSrsSection`, `ChatDailyTargetsStrip`, `ChatStarterSuggestion`, `DefaultChatStarterSuggestions`, `ChatStarterSuggestionChips` |
| [`ConversaMessageList.kt`](../app/src/main/java/com/example/ui/ConversaMessageList.kt) | `ChatMessageList`, `ChatEmptyState`, `AiMessageBubble`, `AiMessageTextContent`, `AiMessageFooterActions`, `resolveBlockWordHighlightRange`, `UserMessageBubble`, `StreamingReplySlot`, `StreamingTutorBubble`, `ThinkingTutorBubble`, `ThinkingStatusRow`, `TutorAvatarHeader`, `TutorDisclosurePill`, `SrsInlineActionButton`, `BonusWordFlowRow`, `ChatStreamAutoFollow`, `TutorTab`, `MessageWordSpan`, `resolveMessageWordSpans`, `buildBilingualMirrorBlocks`, `buildSentenceTranslationPairs`, `previewFsrsIntervalLabel`, `computeUserWordFrequencies` |
| [`ConversaOverlays.kt`](../app/src/main/java/com/example/ui/ConversaOverlays.kt) | `ChatCompactHeaderBar`, `ChatSessionSheet`, `ChatReplyHintsSheet`, `ChatWordDropOverlay` (abre `WordDropPopover`), `ChatEditResubmitDialog`, `ChatDocLanguageModal` (usa `LexiLanguageDrawerSelector`) |
