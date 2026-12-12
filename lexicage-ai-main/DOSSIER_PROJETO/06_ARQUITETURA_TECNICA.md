# 06 — Arquitetura Técnica e Engenharia

> **Referências cruzadas:** [07_BANCO_DE_DADOS_E_MODELOS.md](07_BANCO_DE_DADOS_E_MODELOS.md) · [08_SEGURANCA_E_INFRAESTRUTURA.md](08_SEGURANCA_E_INFRAESTRUTURA.md) · [09_DIAGRAMAS_E_FLUXOS.md](09_DIAGRAMAS_E_FLUXOS.md)

---

## 1. Arquitetura Geral
- **Padrão Arquitetural:** **MVVM Reativo Offline-First + Microkernel Modular de Plugins** em módulo único Gradle (`:app`), acompanhado de um servidor Python independente (`server.py`).
- **Organização de Diretórios (`app/src/main/java/com/example/`):**
  - `MainActivity.kt` — Shell único `ComponentActivity`, edge-to-edge, launchers de permissão/arquivo, navegação por estado.
  - `ui/` — Telas (`LexicoScreen`, `ConversaScreen`, `AjustesScreen`), `BaseViewModel`, `LexiTopBar`, `components/`, `screens/` (`WritingLabScreen`, `DrawingCanvas`, `PluginStoreScreen`), `screens/plugins/` (12 workspaces), `theme/`.
  - `data/` — Repositórios (`VocabularyRepository`, `ChatRepository`), núcleo de plugins (`PluginRegistry`, `PluginContracts`, `LexiCoreBridge`), motores (`SpacedRepetitionEngine`, `ParetoCalculator`), `llm/`, `local/` (Room principal), `cache/` (Room cache), `audio/` (`TtsAudioCache`).
  - `flashcards/` — Algoritmo puro `FSRS` (`FSRS-4.5`) e modelo `Flashcard`.
  - `model/` — Modelos de domínio anotados com `@Immutable`.
  - `speech/` — `SpeechManager`, `VoiceConversationManager`, `VoiceToTextLemmaService`, `ImitazioneSpeechService`, `PhoneticComparisonEngine`.
- **Fluxo de Dados:** Unidirecional (`Room Flow` / `StateFlow` $\rightarrow$ `ViewModel` $\rightarrow$ `Compose UI`), com comunicação desacoplada entre plugins e núcleo via `LexiCoreBridge` e `LexiPluginEventBus` (`SharedFlow`).

---

## 2. Frontend (Android / Jetpack Compose)
- **Framework & Linguagem:** Kotlin `2.2.10` + Jetpack Compose (`composeBom = "2024.09.00"`) + Material 3 (`app/build.gradle.kts`, `gradle/libs.versions.toml`).
- **Gerenciamento de Estado:** `StateFlow` / `MutableStateFlow` em `BaseViewModel` e `WritingLabViewModel` coletados via `collectAsStateWithLifecycle()`.
- **Roteamento:** Controle por índice de aba (`_activeTab: StateFlow<Int>`) em `MainActivity.kt` com `AnimatedContent`, sem rotas URL/Navigation Compose ativas na shell principal (apesar de `navigation-compose` estar nas dependências de `app/build.gradle.kts:93`).
- **Estilização & Performance:** Design System Liquid Glass centralizado (`Theme.kt`, `LexiDesignTokens.kt`), fontes locais (`Plus Jakarta Sans`, `Lora`, `JetBrains Mono`) e modelos `@Immutable` para estabilidade a 60/120 fps.
- **Autenticação:** Não há login de usuário no app; apenas gerenciamento local de chaves de API (Gemini/Custom/HF Token) em `SharedPreferences`.

---

## 3. Camada de IA Nativa e Motor C++ (`cpp/` vs. MediaPipe)
- **Motor Nativo Ativo:** `NativeLlmManager` (`app/src/main/java/com/example/data/llm/NativeLlmManager.kt`) usa **`com.google.mediapipe:tasks-genai:0.10.35`** (`LlmInference`) executado em `Executors.newSingleThreadExecutor()` com `Mutex` (`engineMutex`) e fallback automático GPU $\rightarrow$ CPU, consumindo modelos `.litertlm`.
- **Motor C++ `llama.cpp` (Presente no Repo, Desconectado do Build):**
  - Existem `app/src/main/cpp/CMakeLists.txt`, `app/src/main/cpp/llama_android_jni.cpp`, o diretório `app/src/main/cpp/llama.cpp/` e a classe Kotlin `GgufInferenceEngine.kt` com métodos `external fun nativeLoadModel / nativeGenerate / nativeFreeModel`.
  - **Evidência crucial:** `app/build.gradle.kts` **não configura `externalNativeBuild`**, não há arquivos `.so` em `jniLibs` e nenhuma classe instancia `GgufInferenceEngine`. Assim, na compilação atual, `libllama_android.so` **não é empacotado no APK**.

---

## 4. Backend Auxiliar Python (`server.py`)
- **Framework:** FastAPI + Uvicorn (`server.py`).
- **Serviços e Endpoints:**
  - `GET /` — Status básico da API.
  - `GET /api/health` — Verifica se banco SQLite e SpaCy (`it_core_news_lg`/`sm`) estão prontos.
  - `POST /api/ingest` — Extração de texto de `.pdf` (PyMuPDF), `.docx` (`python-docx`) e texto plano, limpeza, filtragem NER (`PER`, `LOC`, `GPE`) com SpaCy, cálculo Zipf com `wordfreq` e persistência em `lexicage.db`.
  - `POST /api/chat` — Faz matching simples de palavras contra `lemmas` no SQLite e retorna uma resposta **fixa/estática** com palavra bônus `"fondamentale"` (`server.py:293-315`).
- **Middlewares/Guards:** Apenas `CORSMiddleware` permissivo (`allow_origins=["*"]`, `allow_methods=["*"]`). Sem autenticação, sem filas, sem rate limiting.

---

## 5. Build, Tooling e Qualidade
- **Gradle & KSP:** AGP `9.1.1`, KSP `2.3.5` (compilação dos DAOs do Room), `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, JDK 17.
- **Linter Visual:** `scripts/check_design.sh` impede `Color(0x...)` e `FontFamily(...)` fora de `ui/theme/`, `ThemeConfig.kt` e `LexiDesignComponents.kt` (`0` violações na tag `e6-fechada`).
