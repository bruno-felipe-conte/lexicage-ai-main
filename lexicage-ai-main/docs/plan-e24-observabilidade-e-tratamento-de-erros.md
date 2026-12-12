# Plano de Engenharia — Etapa 24 (E24): Observabilidade, Tratamento Estruturado de Erros e Central de Diagnóstico em Todo o App

**Ciclo:** PDCA — Fase `P` (`/plan`)  
**Etapa:** E24 (pós-`e23-fechada` / `v1.9.0`)  
**Data:** 25/11/2026  
**Status:** Aguardando Aprovação (`PENDENTE`)

---

## 1. Diagnóstico do Estado Atual e Referências Oficiais

### Achados na Codebase
- Existem **179 blocos `catch` / `runCatching`** distribuídos em **33 arquivos** do projeto (`LlmBackendArchitecture.kt`: 27, `NativeLlmManager.kt`: 19, `SpeechManager.kt`: 18, `LLMManager.kt`: 12, `VoiceConversationManager.kt`: 8, `GgufInferenceEngine.kt`: 7, `ChatRepository.kt`: 6, `VoiceToTextLemmaService.kt`: 6, `UiPreferencesRepository.kt`: 6, `OfflineDigitalInkOcrService.kt`: 5, `DocumentContextRetriever.kt`: 5, etc.).
- Desses, **16 são `catch (_: Exception)` mudos** e **115 são `runCatching`** onde a maioria usa `.getOrNull()` / `.getOrDefault()` sem `.onFailure`, descartando a causa real do erro.
- Não há `Thread.UncaughtExceptionHandler` persistente para recuperar a causa de um crash nativo/JVM na sessão seguinte, nem uma tela de diagnóstico no app onde o usuário possa ver e copiar o stacktrace/contexto sem precisar de cabo USB e `adb logcat`.

### Referências Técnicas Oficiais
- **Android Uncaught Exception Handling**: `Thread.setDefaultUncaughtExceptionHandler` — [Documentação oficial Java/Android Thread](https://developer.android.com/reference/java/lang/Thread#setDefaultUncaughtExceptionHandler(java.lang.Thread.UncaughtExceptionHandler)).
- **Kotlin Coroutines Exception Handling**: `CoroutineExceptionHandler` + `CancellationException` rethrow obrigatório (para não quebrar cancelamento estruturado de coroutines) — [Documentação oficial Kotlin Coroutines Exceptions](https://kotlinlang.org/docs/exception-handling.html).
- **OWASP MASVS-STORAGE / Logging Hygiene**: Redação obrigatória de credenciais, chaves de API e PII antes de persistir logs locais.

---

## 2. Arquitetura e Fluxo de Diagnóstico (Mermaid)

```mermaid
flowchart TD
    subgraph Fontes["Módulos do App (33 arquivos)"]
        LLM["LLM Cloud & FallbackChain"]
        NATIVE["LiteRT-LM / GGUF JNI / Worker"]
        SPEECH["SpeechManager / VoiceSTT"]
        OCR["DigitalInk OCR / PdfExtractor"]
        STORAGE["Room DB / SecretCipher / Repos"]
        PLUGINS["LexiCoreBridge / Workspaces"]
        CRASH["UncaughtExceptionHandler / Coroutines"]
    end

    subgraph CoreDiag["Núcleo de Diagnóstico (data/diagnostics)"]
        REDACT["SensitiveDataRedactor (Remove API Keys/Bearer)"]
        REPORTER["AppErrorReporter (Ring Buffer 100 + StateFlow)"]
        STORE["Persistência Rotativa Local (error_log.jsonl <= 256KB + last_crash.json)"]
    end

    subgraph UI["Superfícies de Diagnóstico (Jetpack Compose)"]
        BANNER["Feedback Inline com Código ERR-* + Botão Detalhes"]
        MODAL["ErrorDetailModal (Causa, Operação, Stacktrace, Copiar)"]
        PANEL["Central de Diagnóstico em Ajustes > Dados (Filtro, Exportar, Limpar)"]
    end

    LLM --> REPORTER
    NATIVE --> REPORTER
    SPEECH --> REPORTER
    OCR --> REPORTER
    STORAGE --> REPORTER
    PLUGINS --> REPORTER
    CRASH --> REPORTER

    REPORTER --> REDACT
    REDACT --> STORE
    REPORTER --> BANNER
    BANNER --> MODAL
    REPORTER --> PANEL
```

### Regra de Ouro para Coroutines (`CancellationException`)
Todo helper `runCatchingReported` e todo `catch` padronizado **DEVE relançar `kotlinx.coroutines.CancellationException`** imediatamente sem registrá-la como erro, preservando a concorrência estruturada do Kotlin.

---

## 3. Requisitos Cobertos (`RF-49` a `RF-55` / `RNF-20` a `RNF-22`)

| ID | Descrição | Critério de Aceite Verificável |
| :--- | :--- | :--- |
| **RF-49** | Núcleo `AppErrorReporter` + Taxonomia `ERR-<DOMINIO>-<CODIGO>` | Cada erro capturado gera um `DiagnosticEvent` imutável (`@Immutable`) com ID, timestamp ISO-8601, severidade (`WARN`, `ERROR`, `FATAL`), domínio (`LLM_CLOUD`, `LLM_ON_DEVICE`, `SPEECH_AUDIO`, `OCR_WRITING`, `STORAGE_SECURITY`, `PLUGIN_WORKSPACE`, `CRASH_UNCAUGHT`), código padronizado (ex.: `ERR-LLM-HTTP-401`, `ERR-GGUF-OOM`), operação, mensagem amigável, causa técnica (`exceptionClass` + `rootCauseMessage`) e frames relevantes do stacktrace. |
| **RF-50** | Persistência Local Rotativa + Captura Pós-Crash (`UncaughtExceptionHandler`) | Logs são gravados localmente em `filesDir/diagnostics/error_log.jsonl` com rotação automática em 256 KB (100% offline, zero envio externo). Exceções fatais não tratadas na thread principal/background salvam `last_crash.json` antes de encerrar o processo e são carregadas na abertura seguinte com alerta de diagnóstico. |
| **RF-51** | Instrumentação Completa de LLMs Cloud, On-Device, GGUF JNI e Parser | Todos os caminhos de falha em `LlmBackendArchitecture`, `LLMManager`, `NativeLlmManager`, `GgufInferenceEngine`, `NativeModelDownloadWorker`, `LlmSettingsRepository` e `TutorTurnParser` reportam ao `AppErrorReporter` com contexto do provedor, modelo, código HTTP/JNI e etapa (Fase 1 streaming vs Fase 2 JSON). |
| **RF-52** | Instrumentação de Voz (`SpeechManager`), OCR (`OfflineDigitalInkOcrService`), PDF e Banco/Segurança (`SecretCipher`, `ChatRepository`, `VocabularyRepository`) | Substituição dos `catch (_: Exception)` e `runCatching` silenciosos por captura estruturada com códigos `ERR-SPEECH-*`, `ERR-OCR-*`, `ERR-PDF-*`, `ERR-CRYPTO-*` e `ERR-DB-*`. |
| **RF-53** | Instrumentação dos ViewModels (`BaseViewModel`, `WritingLabViewModel`) e Plugins (`LexiCoreBridge`, Workspaces) | Falhas em `ConversaScreen`, `WritingLabScreen`, `LexicoScreen` e nos 12 plugins expõem o último `DiagnosticEvent` relevante para a UI com código `[ERR-...]` e opção de abrir detalhes técnicos. |
| **RF-54** | Central de Diagnóstico na UI (`AjustesScreen > Dados`) + Modal de Inspeção Rápida | Nova seção **"Diagnóstico & Registro de Erros"** na aba `Dados` de `AjustesScreen` com: resumo de saúde (contagem de erros/avisos e alerta de crash anterior), filtro por domínio, lista de eventos expansível com stacktrace em fonte mono (`JetBrains Mono`), botão **"Copiar Relatório de Diagnóstico"** (inclui versão do app, SDK Android, RAM disponível, backend ativo e logs) e botão **"Limpar Registros"** (todos com alvo $\ge 48\,\text{dp}$). |
| **RF-55** | Botão "Ver Detalhes do Erro" Inline nos Erros de Chat e Escrita | Nos cards de erro de `ConversaScreen` (`chat_turn_error_card`) e `WritingLabScreen`, adicionar ação **"Ver Causa"** ($\ge 48\,\text{dp}$) que abre o modal `ErrorDetailDialog` com o diagnóstico exato do que falhou e botão de cópia em 1 toque. |
| **RNF-20** | Redação Automática de Segredos (`SensitiveDataRedactor`) | Chaves de API (`AIza...`, `sk-...`, `gsk_...`), tokens `Bearer`, headers `x-goog-api-key` e caminhos pessoais sensíveis são mascarados como `[REDACTED]` antes de entrar na memória do reporter, no disco ou na área de transferência. |
| **RNF-21** | Preservação de Cancelamento de Coroutines | `CancellationException` nunca é engolida nem logada como falha; é sempre relançada. |
| **RNF-22** | Conformidade Visual & Testes | `scripts/check_design.sh` = 0 violações, alvos de toque $\ge 48\,\text{dp}$, `@Immutable` nos modelos de diagnóstico e 100% da suíte `testDebugUnitTest` verde. |

---

## 4. Tabela das 5 Fronteiras (E24)

| Fronteira | Risco / Comportamento | Garantia Arquitetural |
| :--- | :--- | :--- |
| **1. Leitura** | Usuário vê apenas `"Erro na conversa"` sem saber se foi chave inválida, modelo 404, falta de RAM no GGUF, erro de microfone ou JSON truncado | Código estruturado `[ERR-DOMINIO-CAUSA]` + modal e painel em `Ajustes > Dados` com causa-raiz, operação e stacktrace legível em `JetBrains Mono`. |
| **2. Tempo** | Crash fatal fecha o app antes que o usuário veja o erro; I/O de log bloqueando a Main Thread | `UncaughtExceptionHandler` grava `last_crash.json` de forma síncrona mínima apenas no crash fatal; demais eventos usam buffer em memória + escrita assíncrona em `Dispatchers.IO`. |
| **3. Estado** | Crescimento infinito de logs em memória ou disco | Ring buffer limitado a 100 eventos em memória e rotação automática do arquivo `error_log.jsonl` ao atingir 256 KB. |
| **4. Módulo** | Acoplamento circular entre módulos e UI de diagnóstico | `AppErrorReporter` vive em `com.example.data.diagnostics` sem dependência de UI; telas e ViewModels apenas consomem `StateFlow<List<DiagnosticEvent>>`. |
| **5. Ciclo** | Regressão em fluxos existentes ao substituir `runCatching` | Helper `runCatchingReported` preserva exatamente a mesma semântica de retorno `Result<T>` do Kotlin padrão (exceto por relançar `CancellationException` e registrar a falha). |

---

## 5. Threat Model (STRIDE) & Segurança (Regra 1.6 e Seção 5)

| Ameaça (STRIDE) | Cenário no Sistema de Diagnóstico | Mitigação |
| :--- | :--- | :--- |
| **Information Disclosure (Vazamento de Segredos)** | Usuário clica em "Copiar Relatório de Diagnóstico" para colar num chat/GitHub e a mensagem de erro HTTP contém a `GEMINI_API_KEY` ou token `Bearer` | `SensitiveDataRedactor` aplica regex de sanitização (`AIza[0-9A-Za-z\-_]{20,}`, `sk-[A-Za-z0-9\-_]{16,}`, `gsk_[A-Za-z0-9]{16,}`, `Bearer\s+\S+`, `key=[^&\s]+`) substituindo por `[REDACTED]` antes de armazenar ou copiar. |
| **Denial of Service (Disk Exhaustion)** | Loop de erro de áudio ou rede gerando milhares de logs por minuto e enchendo o armazenamento interno | Deduplicação por janela de 2 segundos para erros idênticos consecutivos + teto rígido de 100 itens em RAM e 256 KB em disco. |
| **Tampering / Crash Loop** | Falha ao ler `error_log.jsonl` corrompido na inicialização | Leitura linha a linha tolerante a falhas; se o arquivo estiver corrompido, é truncado com segurança sem impedir o boot do app. |

---

## 6. Decomposição em Tarefas Atômicas (1 Commit por Tarefa)

| Ordem | Tarefa | Arquivos Principais | Critério de Aceite / Teste |
| :---: | :--- | :--- | :--- |
| **T1** | **Núcleo `AppErrorReporter`, `DiagnosticEvent`, `SensitiveDataRedactor`, Persistência Rotativa e `UncaughtExceptionHandler` (`RF-49`, `RF-50`, `RNF-20`, `RNF-21`)** | `AppErrorReporter.kt`, `DiagnosticModels.kt`, `SensitiveDataRedactor.kt`, `AppErrorReporterTest.kt` | Testes unitários validando: redação de chaves `AIza`/`sk-`/`Bearer`, preservação de `CancellationException`, deduplicação, rotação de arquivo, recuperação de `last_crash.json` e geração do relatório de diagnóstico. |
| **T2** | **Instrumentação Completa do Pipeline LLM Cloud, On-Device, GGUF JNI, Worker e Parser (`RF-51`)** | `LlmBackendArchitecture.kt`, `LLMManager.kt`, `NativeLlmManager.kt`, `GgufInferenceEngine.kt`, `NativeModelDownloadWorker.kt`, `LlmSettingsRepository.kt`, `TutorTurnParser.kt` | Toda falha HTTP (400/401/403/404/429/5xx), timeout, erro de parse JSON, falha de checksum/download, guarda de RAM ou erro JNI registra `DiagnosticEvent` com provedor, modelo e código `ERR-LLM-*` / `ERR-NATIVE-*`. |
| **T3** | **Instrumentação de Voz (`SpeechManager`, `VoiceConversationManager`, `VoiceToTextLemmaService`), OCR (`OfflineDigitalInkOcrService`), PDF (`PdfTextExtractor`) e Segurança/Banco (`SecretCipher`, `ChatRepository`, `VocabularyRepository`) (`RF-52`)** | `SpeechManager.kt`, `VoiceConversationManager.kt`, `VoiceToTextLemmaService.kt`, `OfflineDigitalInkOcrService.kt`, `PdfTextExtractor.kt`, `SecretCipher.kt`, `ChatRepository.kt`, `VocabularyRepository.kt` | Eliminação de `catch (_: Exception)` mudos; erros de STT/TTS (com mapeamento legível dos códigos de `SpeechRecognizer.ERROR_*`), OCR, PDF, Keystore e Room registrados com códigos `ERR-SPEECH-*`, `ERR-OCR-*`, `ERR-PDF-*`, `ERR-CRYPTO-*`, `ERR-DB-*`. |
| **T4** | **Instrumentação de ViewModels (`BaseViewModel`, `WritingLabViewModel`), `MainActivity` (crash handler) e Plugins (`LexiCoreBridge`, Workspaces) (`RF-50`, `RF-53`)** | `MainActivity.kt`, `BaseViewModel.kt`, `WritingLabViewModel.kt`, `LexiCoreBridge.kt`, workspaces de plugins | `UncaughtExceptionHandler` ativo no boot; `ChatTurnError` enriquecido com `diagnosticCode` e `diagnosticEventId`; falhas de escrita/plugins conectadas ao `AppErrorReporter`. |
| **T5** | **Central de Diagnóstico em `AjustesScreen > Dados` + Modal "Ver Causa" em `ConversaScreen` e `WritingLabScreen` + Testes E2E (`RF-54`, `RF-55`, `RNF-22`)** | `AjustesScreen.kt`, `ConversaScreen.kt`, `WritingLabScreen.kt`, `ErrorDiagnosticUiComponents.kt`, `AppDiagnosticsE2ETest.kt` | Seção em `Ajustes > Dados` com lista de erros, filtro por domínio, botão "Copiar Relatório de Diagnóstico" e "Limpar Registros"; botão "Ver Causa" no card de erro do Chat/Escrita abrindo `ErrorDetailDialog`; todos os alvos $\ge 48\,\text{dp}$, `check_design.sh` = 0 violações e testes E2E verdes. |

---

## 7. Decisão Arquitetural Vinculada
- [ADR 0022 — Observabilidade, Telemetria Local de Erros e Central de Diagnóstico](adr/0022-observabilidade-telemetria-local-de-erros-e-diagnostico.md)
