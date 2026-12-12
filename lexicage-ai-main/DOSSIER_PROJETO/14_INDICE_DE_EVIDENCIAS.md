# 14 — Índice de Evidências e Rastreabilidade

Todas as afirmações técnicas deste dossiê possuem evidência direta nos arquivos e suítes listados abaixo.

---

## 1. Arquivos-Chave de Código e Configuração

| Categoria | Caminho do Arquivo | O que Comprova |
| :--- | :--- | :--- |
| **Build & Dependências** | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `settings.gradle.kts` | SDK 24–36, Kotlin 2.2.10, MediaPipe GenAI ativo, Firebase comentado, ausência de `externalNativeBuild` C++ |
| **Manifesto & Segurança** | `app/src/main/AndroidManifest.xml`, `app/proguard-rules.pro` | `MainActivity`, permissões (`INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`), `usesCleartextTraffic="false"`, regras R8 |
| **Entry Point & Shell** | `app/src/main/java/com/example/MainActivity.kt`, `app/src/main/java/com/example/ui/BaseViewModel.kt` | Edge-to-edge, navegação por `activeTab` (`AnimatedContent`), `OpenDocument`, estado global |
| **Telas Principais** | `ui/LexicoScreen.kt`, `ui/ConversaScreen.kt`, `ui/screens/WritingLabScreen.kt`, `ui/screens/DrawingCanvas.kt`, `ui/AjustesScreen.kt`, `ui/screens/PluginStoreScreen.kt` | Interfaces, modais (`ImportTextDialog`, `ActivePluginWorkspaceModal`), Palm Rejection, Stroke Eraser |
| **Design System** | `ui/theme/Theme.kt`, `ui/theme/LexiDesignTokens.kt`, `ui/components/LexiDesignComponents.kt`, `model/ThemeConfig.kt`, `scripts/check_design.sh` | 6 temas dinâmicos, tokens Liquid Glass, WCAG 48dp, `@Immutable`, linter com 0 violações |
| **Chat & IA** | `data/ChatRepository.kt`, `data/llm/ContextPackBuilder.kt`, `data/llm/LLMManager.kt`, `data/llm/TutorTurnParser.kt`, `data/llm/UsageEvaluator.kt`, `data/llm/NativeLlmManager.kt`, `data/llm/NativeLlmModels.kt`, `data/llm/GgufInferenceEngine.kt` | Gaiola Léxica (~700 tokens), cascata Gemini/Custom/Ollama/MediaPipe, parser JSON, anti-eco, OCR sem autocorreção, GGUF sem chamadores |
| **Dados & Repetição** | `data/local/LexiCageDatabase.kt`, `data/cache/LemmaCacheDatabase.kt`, `data/VocabularyRepository.kt`, `data/SpacedRepetitionEngine.kt`, `flashcards/FSRS.kt` | 14 tabelas Room v6 + `MIGRATION_5_6`, 2 tabelas cache v2, Pareto 80/20, 3+2 e FSRS-4.5 |
| **Plugins** | `data/PluginRegistry.kt`, `data/PluginContracts.kt`, `data/LexiCoreBridge.kt`, `ui/screens/plugins/*.kt` (12 arquivos) | Catálogo dos 12 plugins, `LexiPluginEventBus`, Anki/Notion HTTPS, Obsidian SAF |
| **Fala & Áudio** | `speech/SpeechManager.kt`, `speech/VoiceConversationManager.kt`, `speech/VoiceToTextLemmaService.kt`, `speech/ImitazioneSpeechService.kt`, `data/audio/TtsAudioCache.kt` | `SpeechRecognizer`, `TextToSpeech`, modo Hands-Free, cache LRU em disco (20 MB) |
| **Backend Python** | `server.py` | FastAPI, SpaCy, `wordfreq`, PyMuPDF, `python-docx`, SQLite `lexicage.db`, `/api/chat` estático |
| **C++ / JNI** | `app/src/main/cpp/CMakeLists.txt`, `app/src/main/cpp/llama_android_jni.cpp` | Código JNI para `llama.cpp` presente, não compilado no APK atual |

---

## 2. Suítes de Testes Automatizados Verificadas (`81/81` Aprovadas)

- `app/src/test/java/com/example/MainActivityAndTabsEndToEndTest.kt`
- `app/src/test/java/com/example/AccessibilityAndThemesE2ETest.kt` (inclui `NarrowViewport360dpAccessibilityTest`)
- `app/src/test/java/com/example/LiquidGlassHarmonizationE2ETest.kt`
- `app/src/test/java/com/example/AllTwelvePluginsEndToEndTest.kt`
- `app/src/test/java/com/example/ThemeContrastAccessibilityTest.kt`
- `app/src/test/java/com/example/ModelStabilityAndSecurityTest.kt`
- `app/src/test/java/com/example/DrawingCanvasEraserAndTouchTest.kt`
- `app/src/test/java/com/example/LlmAndSpeechPipelineTest.kt`
- `app/src/test/java/com/example/TtsAudioCacheTest.kt`
- `app/src/test/java/com/example/ExampleRobolectricTest.kt` e `ExampleUnitTest.kt`
- `app/src/test/java/com/example/chat/{LearnedWordsRuleTest,NativeLlmIntegrationTest,TutorTurnParserTest,UsageEvaluatorTest}.kt`
- `app/src/test/java/com/example/flashcards/FSRSUnitTest.kt`
- `app/src/test/java/com/example/speech/SpeechManagerAudioCacheIntegrationTest.kt`
- `app/src/test/java/com/example/vocab/VocabolarioPropertiesUnitTest.kt`
