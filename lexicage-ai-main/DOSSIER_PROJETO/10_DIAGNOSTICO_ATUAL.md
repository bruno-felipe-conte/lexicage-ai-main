# 10 — Estado Atual e Diagnóstico do Projeto

> **Referências cruzadas:** [01_IDENTIDADE_E_CONCEPCAO.md](01_IDENTIDADE_E_CONCEPCAO.md) · [06_ARQUITETURA_TECNICA.md](06_ARQUITETURA_TECNICA.md) · [08_SEGURANCA_E_INFRAESTRUTURA.md](08_SEGURANCA_E_INFRAESTRUTURA.md)

Este diagnóstico consolida exclusivamente fatos observados no repositório, **sem realizar alterações corretivas**.

---

## 1. Funcionalidades Concluídas e Validadas
- Fluxo principal do **Léxico** (ingestão de texto colado/arquivo texto, amostra *Il Gattopardo*, Pareto 2 camadas, 5 slots diários).
- Sistema de **Chat com Gaiola Léxica**, isolamento de conversas, regra 3+2 (`UsageEvaluator`, `ChatRepository`), conselhos gramaticais e parser resiliente `TutorTurnParser`.
- **Laboratório de Escrita** com `DrawingCanvas`, Modo Caneta Exclusiva (*Palm Rejection*), borracha por traço (`isPointNearStroke`) e feedback claro de falha OCR.
- **Sistema de Design Liquid Glass** em 6 temas dinâmicos, alvos táteis WCAG 2.2 AA ($\ge 48\,\text{dp}$), `@Immutable` nos modelos e `0` violações em `scripts/check_design.sh`.
- **Suíte de 81 testes unitários e Robolectric E2E** executando com 100% de aprovação.
- **Cache LRU de Áudio TTS (20 MB)** integrado ao `SpeechManager`.

## 2. Funcionalidades Parcialmente Concluídas / Desconectadas
1. **Motor C++ `llama.cpp` vs. MediaPipe:** Os fontes `app/src/main/cpp/` (`CMakeLists.txt`, `llama_android_jni.cpp`) e `GgufInferenceEngine.kt` existem no projeto, mas **não estão ligados ao build Gradle** (`externalNativeBuild` ausente) e `GgufInferenceEngine` não possui nenhum chamador. O app usa exclusivamente **MediaPipe `LlmInference`** (`.litertlm`).
2. **Backend FastAPI (`server.py`):** Implementa `/api/ingest` (PDF/DOCX + SpaCy + `wordfreq`) e `/api/chat`, mas no app Android apenas `/api/health` é chamado. Além disso, `server.py:293-296` retorna uma resposta estática no `/api/chat`.
3. **Leitura de PDF no Cliente Android:** `MainActivity.kt:151` aceita `application/pdf` no seletor de arquivos, mas `VocabularyRepository.ingestDocument` lê o `InputStream` como texto UTF-8 puro (`bufferedReader().readText()`), corrompendo PDFs binários se selecionados diretamente.
4. **Streaming HTTP no Chat:** `TutorTurnParser.extractStreamingReply` e callbacks de UI estão prontos, mas as chamadas OkHttp em `LLMManager` ainda são em lote único síncrono.
5. **Suporte Multi-Idioma:** UI permite escolher outros idiomas em `TopLanguagesSelectorCard`, porém `ContextPackBuilder`, tabela Zipf e conteúdos curados dos plugins são focados em **Italiano $\leftrightarrow$ Português**.

## 3. Código Não Utilizado e Dependências Ociosas
- **Código Kotlin/C++ sem chamadores ativos:** `GgufInferenceEngine.kt` e `app/src/main/cpp/`.
- **Dependências declaradas em `gradle/libs.versions.toml` e não usadas em `app/build.gradle.kts`:** `retrofit`, `converter-moshi`, `moshi-*`, `coil-compose`, `accompanist-permissions`, `play-services-location`, `androidx-camera-*`, `firebase-*`, `credentials`, `googleid`.
- **Dependência incluída em `app/build.gradle.kts` sem uso de rotas na shell principal:** `androidx-navigation-compose` (a navegação usa `activeTab: Int`).

## 4. Inconsistências entre Documentação e Código
- `CHANGELOG.md` (v1.4.0) e `docs/03-arquitetura.md` afirmam que `libllama_android.so` foi compilada e integrada em `NativeLlmManager`; na realidade `NativeLlmManager` usa MediaPipe GenAI e `libllama_android.so` não é compilada no Gradle.
- `app/proguard-rules.pro:11` declara `-keep class com.example.data.llm.NativeLlmManager { native <methods>; }`, mas `NativeLlmManager` não possui métodos `native` (quem os possui é `GgufInferenceEngine`).

## 5. Dívidas Técnicas, Segurança, Desempenho e Escalabilidade
- **Segurança:** Chaves de API salvas sem criptografia em `SharedPreferences`; build `release` assinado com `debug.keystore` e sem minificação (`isMinifyEnabled = false`); `allowBackup="true"`.
- **Conectividade Local (`http://`):** `usesCleartextTraffic="false"` bloqueia por padrão conexões HTTP locais com `Ollama` (`http://10.0.2.2:11434`) e `server.py` (`http://10.0.2.2:8000`) em Android API 28+.
- **Banco de Dados:** `LemmaCacheDatabase` usa `fallbackToDestructiveMigration(dropAllTables = true)` e `LexiCageDatabase` não exporta schemas (`exportSchema = false`). `BaseViewModel` centraliza muitos fluxos em uma única classe (622 linhas), tendendo a crescer se novos módulos forem acoplados diretamente a ela.
- **Pontos que requerem validação prática em dispositivo físico (ARM64):** Inferência GPU/CPU do MediaPipe (`.litertlm`), gravação/reconhecimento real via `SpeechRecognizer`, fluxos SAF do `ObsidianVaultSyncWorkspace` e escrita com caneta Stylus no `DrawingCanvas`.
