# Mapa de Conexões do Projeto (`LexiCage AI`)

> **Fonte estruturada:** [`docs/mapa.json`](mapa.json) · **Verificador:** [`scripts/verificar-mapa.js`](../scripts/verificar-mapa.js) (`npm run mapa:check` ou `node scripts/verificar-mapa.js`).
> Antes de alterar funções estruturais, consulte os nós e conexões afetados abaixo; após alterar arquivos mapeados, atualize `docs/MAPA.md` e `docs/mapa.json` e execute a verificação.

## Nós Arquiteturais Principais

| Nó | Camada | Arquivo | Responsabilidade |
| :--- | :---: | :--- | :--- |
| `MainActivity` | `ui` | [`app/src/main/java/com/example/MainActivity.kt`](../app/src/main/java/com/example/MainActivity.kt) | Host Activity, navegação principal, permissões SAF/áudio, deep-links e ciclo de memória |
| `BaseViewModel` | `ui` | [`app/src/main/java/com/example/ui/BaseViewModel.kt`](../app/src/main/java/com/example/ui/BaseViewModel.kt) | Estado global do app, fluxos Chat/Léxico/Idiomas/FSRS, anexos múltiplos e guarda de idioma |
| `ConversaScreen` | `ui` | [`app/src/main/java/com/example/ui/ConversaScreen.kt`](../app/src/main/java/com/example/ui/ConversaScreen.kt) | Tela de conversa com tutor, streaming, traduções, anexos N:N e shadowing inline |
| `LexicoScreen` | `ui` | [`app/src/main/java/com/example/ui/LexicoScreen.kt`](../app/src/main/java/com/example/ui/LexicoScreen.kt) | Léxico por idioma, fila otimista de revisão rápida e acesso ao Palácio |
| `AjustesScreen` | `ui` | [`app/src/main/java/com/example/ui/AjustesScreen.kt`](../app/src/main/java/com/example/ui/AjustesScreen.kt) | Ajustes categorizados (IA, Idiomas, Voz, Backup, Diagnóstico) |
| `WritingLabScreen` | `ui` | [`app/src/main/java/com/example/ui/screens/WritingLabScreen.kt`](../app/src/main/java/com/example/ui/screens/WritingLabScreen.kt) | Laboratório de escrita manuscrita e ditado por idioma |
| `WritingLabViewModel` | `ui` | [`app/src/main/java/com/example/ui/screens/WritingLabViewModel.kt`](../app/src/main/java/com/example/ui/screens/WritingLabViewModel.kt) | Estado de canvas, OCR Digital Ink/Gemini e análise gramatical |
| `LanguageCatalog` | `core` | [`app/src/main/java/com/example/core/language/LanguageCatalog.kt`](../app/src/main/java/com/example/core/language/LanguageCatalog.kt) | Fonte única da verdade para idiomas, BCP-47, seeds e regras |
| `PtBrPhoneticFallback` | `core` | [`app/src/main/java/com/example/core/language/PtBrPhoneticFallback.kt`](../app/src/main/java/com/example/core/language/PtBrPhoneticFallback.kt) | Estimador determinístico de pronúncia PT-BR silabada e dica articulatória |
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
| `HybridTtsRouter` | `tts` | [`app/src/main/java/com/example/core/tts/HybridTtsRouter.kt`](../app/src/main/java/com/example/core/tts/HybridTtsRouter.kt) | Roteador TTS Cache LRU -> Online -> Piper Offline -> SystemTTS |
| `TtsModels` | `tts` | [`app/src/main/java/com/example/core/tts/TtsModels.kt`](../app/src/main/java/com/example/core/tts/TtsModels.kt) | Catálogo de vozes online e specs de modelos Piper |
| `TtsDiskCache` | `tts` | [`app/src/main/java/com/example/core/tts/TtsDiskCache.kt`](../app/src/main/java/com/example/core/tts/TtsDiskCache.kt) | Cache LRU chaveado por provedor, voz, velocidade, locale e estilo |
| `OnlineTtsEngine` | `tts` | [`app/src/main/java/com/example/core/tts/engines/OnlineTtsEngine.kt`](../app/src/main/java/com/example/core/tts/engines/OnlineTtsEngine.kt) | Motor TTS remoto via proxy unificado ou Gemini direto |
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
| `LexiCageDatabase` | `data` | [`app/src/main/java/com/example/data/local/LexiCageDatabase.kt`](../app/src/main/java/com/example/data/local/LexiCageDatabase.kt) | Banco Room v17 e migrations aditivas `v1..v17` |
| `ChatDao` | `data` | [`app/src/main/java/com/example/data/local/ChatDao.kt`](../app/src/main/java/com/example/data/local/ChatDao.kt) | DAOs Room para Conversa, Mensagem FTS4, Lema, Documento e Logs |
| `ChatRepository` | `data` | [`app/src/main/java/com/example/data/ChatRepository.kt`](../app/src/main/java/com/example/data/ChatRepository.kt) | Fluxo conversacional, anexos N:N multi-documento, FTS4 e triggers SRS |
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
    ConversaScreen --> LexiLanguageDrawerSelector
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
    OnlineTtsEngine --> TtsProxyServer
    LexiDueCardsWidgetProvider --> LexiCageDatabase
    DailyReviewReminderWorker --> LexiCageDatabase
    PluginRegistry --> LexiCoreBridge
```
