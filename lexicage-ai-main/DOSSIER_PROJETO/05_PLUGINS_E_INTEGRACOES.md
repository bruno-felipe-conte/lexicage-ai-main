# 05 — Plugins, Ferramentas e Integrações

> **Referências cruzadas:** [02_INVENTARIO_DE_FUNCIONALIDADES.md](02_INVENTARIO_DE_FUNCIONALIDADES.md) · [06_ARQUITETURA_TECNICA.md](06_ARQUITETURA_TECNICA.md) · [10_DIAGNOSTICO_ATUAL.md](10_DIAGNOSTICO_ATUAL.md)

---

## 1. Arquitetura do Ecossistema de Plugins

O sistema de plugins do **LexiCage AI** não carrega APKs ou binários externos dinamicamente: todos os 12 plugins são **módulos internos compilados no app** e registrados no catálogo estático `PluginRegistry.DEFAULT_CATALOG` (`PluginRegistry.kt:379-599`), com estado de instalação e fixação na barra superior persistidos em `SharedPreferences` (`lexicage_plugins_prefs`).

- **Contrato (`PluginContracts.kt`):** Define `LexiPluginContract`, `PluginDescriptor`, `PluginCategory` (`STUDY_TOOL`, `AUDIO_IMMERSION`, `CONNECTOR`), `PluginPermission` (`READ_LEXICON`, `MUTATE_3PLUS2_STAGE`, `AUDIO_PLAYBACK`, `AUDIO_MIC`, `NETWORK_WEBHOOK`, `LOCAL_STORAGE_SAF`), `InstallState` e `PluginLifecycleState`.
- **Ponte Reativa (`LexiCoreBridge.kt`):** Entrega `StateFlow`s de lemas, slots diários, favoritos/dificuldades e estatísticas 3+2, além de callbacks (`onSpeakText`, `onAdvanceRetention`, `onFailRetention`, `onExtractLemmas`).
- **Barramento de Eventos (`LexiPluginEventBus`):** `MutableSharedFlow` com 8 tipos de eventos (`OnLemmaExtracted`, `OnRetentionChanged`, `OnVaultSyncRequested`, `OnPluginLifecycleChanged`, `OnDaily3Plus2Scheduled`, `OnPronunciationEvaluated`, `OnFavoriteToggled`, `OnDifficultyChanged`), exibidos ao vivo no banner do `ActivePluginWorkspaceModal`.

---

## 2. Catálogo Individual dos 12 Plugins Internos

| ID (`PluginRegistry`) | Nome | Instalado por Padrão? | Integrações / APIs / Hardware | Situação Real |
| :--- | :--- | :---: | :--- | :--- |
| `storie` | Histórias & Filosofia Bilíngue | **Sim** (seed v2) | `StoriaRepository` (Room), `LLMManager.enrichBilingualStoryWithOutcome`, `SpeechManager` (TTS) | **IMPLEMENTADO E VALIDADO** |
| `flashcards_3plus2` | Flashcards Inteligentes FSRS | Não (instalável 1-clique) | `FSRS` (FSRS-4.5), `LexiCoreBridge` (3+2), `SpeechManager` (TTS) | **IMPLEMENTADO E VALIDADO** |
| `vocabolario` | Dicionário & Explorador Lexical | Não | `LexiCoreBridge` (`lemmasState`, favoritos), `SpeechManager` (TTS) | **IMPLEMENTADO E VALIDADO** |
| `imitazione` | Sombra & Imitação de Pronúncia | Não | `ImitazioneSpeechService`, `PhoneticComparisonEngine`, `RECORD_AUDIO`, TTS | **IMPLEMENTADO E VALIDADO** (mic real depende de device) |
| `dialoghi` | Diálogos Contextuais Interativos | Não | Dados curados locais, `SpeechManager` (TTS) | **IMPLEMENTADO E VALIDADO** |
| `connector_anki_notion` | Conector Anki & Notion | Não | Exportação CSV local + Webhook **HTTPS** via `OkHttpClient` (`AnkiNotionConnectorWorkspace.kt`) | **IMPLEMENTADO E VALIDADO** (webhook real depende de endpoint externo) |
| `reader_italian_news` | Leitor de Artigos Italianos | Não | `CURATED_ITALIAN_ARTICLES` (`PluginRegistry.kt:601`), extração Pareto 1-clique para Room, TTS | **IMPLEMENTADO E VALIDADO** (artigos embutidos, sem RSS/web scraping) |
| `connector_obsidian_vault` | Sincronizador Obsidian Vault | Não | Android SAF (`ACTION_OPEN_DOCUMENT_TREE` / `DocumentFile`) para gravar `.md` + YAML frontmatter | **IMPLEMENTADO, NÃO VALIDADO** (SAF requer device) |
| `study_lyric_sync` | Karaokê & Sincronizador Lírico | Não | `LYRIC_TRACK_SAMPLES` (`PluginRegistry.kt:625`), `SpeechManager` (TTS) | **IMPLEMENTADO E VALIDADO** |
| `study_socratic_cage` | Roleplay Socrático | Não | `SOCRATIC_SCENARIOS`, `LLMManager.generateFreeformPrompt`, avanço 3+2 | **IMPLEMENTADO E VALIDADO** |
| `study_graded_story_gen` | Contos Graduados | Não | `LLMManager.generateFreeformPrompt`, `LexiCoreBridge`, TTS | **IMPLEMENTADO E VALIDADO** |
| `study_shadowing_lab` | Laboratório de Prosódia & Shadowing | Não | `SHADOWING_DRILLS` (`PluginRegistry.kt:691`), `ImitazioneSpeechService`, TTS | **IMPLEMENTADO E VALIDADO** |

---

## 3. Serviços Externos, APIs e Integrações Diretas no Código

1. **Google Gemini REST API (`generativelanguage.googleapis.com`):**
   - **Finalidade:** Chat tutor (`generateContent`), OCR manuscrito multimodal (`inline_data` PNG Base64), análise de escrita, geração em plugins e descoberta dinâmica de modelos (`/v1beta/models`).
   - **Autenticação:** Query parameter `?key=...` via `LLMConfig.geminiApiKey` ou `BuildConfig.GEMINI_API_KEY` (`.env`).
   - **Situação:** **IMPLEMENTADO E VALIDADO** (parsing/fallback testados; execução cloud requer chave e rede).
2. **APIs Compatíveis com OpenAI (Groq, OpenAI, OpenRouter):**
   - **Finalidade:** Provedor alternativo (`LLMProvider.CUSTOM_API`) via `{customBaseUrl}/chat/completions`.
   - **Autenticação:** Header `Authorization: Bearer {customApiKey}`.
   - **Situação:** **IMPLEMENTADO, NÃO VALIDADO** (requer chave externa).
3. **Ollama Local (`{ollamaBaseUrl}/api/chat`):**
   - **Finalidade:** Inferência em rede local / máquina host (`http://10.0.2.2:11434`).
   - **Limitação crítica:** Como `AndroidManifest.xml` define `android:usesCleartextTraffic="false"`, conexões `http://` (não-HTTPS) são **bloqueadas pelo Android em dispositivos reais/emuladores API 28+** a menos que seja configurado HTTPS ou exceção de rede.
   - **Situação:** **IMPLEMENTADO, NÃO VALIDADO**.
4. **Hugging Face Hub + MediaPipe GenAI (`NativeLlmManager.kt`):**
   - **Finalidade:** Download de pacotes `.litertlm` (`Gemma 3 1B-IT` e `Qwen3-1.7B`) com suporte a Bearer token (`_hfToken`) para repositórios *gated* e execução local GPU/CPU via `com.google.mediapipe.tasks.genai.llminference.LlmInference`.
   - **Situação:** **IMPLEMENTADO E VALIDADO** (catálogo/estado testados; inferência `.litertlm` requer device ARM64).
5. **Android `TextToSpeech`, `SpeechRecognizer` e `MediaPlayer` (`SpeechManager.kt`):**
   - **Finalidade:** Síntese de voz em italiano com cache em disco (`TtsAudioCache`) e reconhecimento de fala contínuo.
   - **Permissão:** `RECORD_AUDIO`.
   - **Situação:** **IMPLEMENTADO E VALIDADO** (cache e fluxos testados; reconhecimento real depende de app Google/TTS no device).
6. **Notion Webhook (`AnkiNotionConnectorWorkspace.kt`):**
   - **Finalidade:** Envio de JSON via POST HTTPS; valida estritamente prefixo `https://` na borda do cliente.
   - **Situação:** **IMPLEMENTADO E VALIDADO** (validação HTTPS testada; entrega externa depende de URL real).
7. **Backend Python Local (`server.py`):**
   - **Finalidade:** FastAPI com SpaCy + `wordfreq` + PyMuPDF + `python-docx` + SQLite (`lexicage.db`).
   - **Uso real no app:** Apenas o botão de teste em `AjustesScreen.kt:1197` consulta `GET /api/health`. Os endpoints `POST /api/ingest` e `POST /api/chat` **não são consumidos pelo app Android**. (Além disso, `http://10.0.2.2:8000` sofre bloqueio de `usesCleartextTraffic="false"`).
   - **Situação:** **PARCIALMENTE IMPLEMENTADO** (servidor standalone completo, mas desconectado do fluxo principal do app).
8. **Firebase AI / AppCheck / Retrofit / CameraX / Play Services Location:**
   - **Evidência:** Presentes em `gradle/libs.versions.toml`, porém **comentados ou não incluídos** em `app/build.gradle.kts`.
   - **Situação:** **DESCONTINUADO / NÃO UTILIZADO**.
