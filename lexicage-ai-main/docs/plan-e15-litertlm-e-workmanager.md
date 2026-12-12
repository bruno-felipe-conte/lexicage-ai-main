# Plano de Engenharia — Etapa 15 (E15 / BUR-08): Migração para `litertlm-android` + Downloads em `WorkManager` Foreground

> **Etapa:** E15 · **Fase:** P (`/plan`) · **Data:** 22/11/2026  
> **Pré-requisito:** Etapa 14 fechada (`e14-fechada` · `2c2b621`) e Release `v1.6.0` homologada  
> **ADR Vinculado:** [ADR 0014](adr/0014-migracao-litertlm-android-e-workmanager-downloads.md)  
> **Buraco Alvo:** `BUR-08` em [`docs/05-buracos.md`](05-buracos.md)  
> **Status:** ⏳ Aguardando aprovação explícita (`"aprovado"`) antes de qualquer código (`/build`).

---

## 1. Problema & Objetivo (Seção 5 da Auditoria — `BUR-08`)

1. **`mediapipe-tasks-genai:0.10.35` está depreciado:** a compilação atual gera 9 warnings de `LlmInference is deprecated` em `NativeLlmManager.kt`, não oferece streaming nativo via `Flow`/`Conversation` com o contrato `LlmBackend.stream(...)` criado na E14 e não utiliza a nova geração `Engine`/`Conversation` do Google AI Edge LiteRT-LM.
2. **Downloads longos de modelos (500 MB – 2 GB) rodam em `CoroutineScope` em processo:** se o usuário minimizar o app ou o sistema aplicar Doze/kill em background, o download interrompe sem notificação persistente nem retomada automática gerenciada pelo SO.

**Meta da E15:**
- Substituir `com.google.mediapipe:tasks-genai` por `com.google.ai.edge.litertlm:litertlm-android` (versão fixa confirmada no Maven/Google repo no momento do `/build`, ex.: `0.19.1` ou última estável publicada).
- Migrar `NativeLlmManager` para `Engine` + `Conversation` preservando **todos os guards da E12** (GPU Crash Guard síncrono `commit()`, `onTrimMemory`, `Mutex`, `AtomicInteger`, limite de RAM e orçamento de tokens) e plugar **streaming on-device real** no slot `NativeOnDeviceLlmBackend.stream(...)` (previsto na E14!).
- Migrar downloads de modelos para `NativeModelDownloadWorker : CoroutineWorker` via `androidx.work:work-runtime-ktx:2.12.0` com `ForegroundInfo` (`ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC` obrigatório em `targetSdk = 36`), mantendo retomada HTTP `Range` (`206`), checagem de disco e verificação SHA-256 (`lfs.oid`) da E12.

---

## 2. Referências Oficiais Confirmadas (Regra 5)

| Biblioteca | Versão Alvo (fixada em `libs.versions.toml`) | Requisitos / APIs Oficiais | Fonte |
| :--- | :--- | :--- | :--- |
| **Google AI Edge LiteRT-LM** | `com.google.ai.edge.litertlm:litertlm-android` (`0.19.1` ou última estável verificada no Gradle sync) | `Engine(EngineConfig(...))`, `engine.initialize()`, `engine.createConversation(...)`, `conversation.sendMessageAsync(...)` (`Flow`), `AutoCloseable` | Google AI Edge LiteRT-LM Android Docs / Maven Central |
| **AndroidX WorkManager** | `androidx.work:work-runtime-ktx:2.12.0` (+ `work-testing:2.12.0` em `testImplementation`) | `minSdk >= 24` (projeto usa `minSdk = 24`), `CoroutineWorker`, `ForegroundInfo(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC)` em API 34+, `SystemForegroundService` no Manifest | Android Developers — WorkManager & Long-running Workers |

---

## 3. Arquitetura & Fronteiras de Confiança

```mermaid
flowchart TB
    UI["NativeLlmCatalogCard / ConversaScreen"]
    MGR["NativeLlmManager\n(Estado, GPU Crash Guard, Mutex, onTrimMemory)"]

    subgraph INFERENCE["Inferência On-Device (LiteRT-LM)"]
        ENG["LiteRT-LM Engine\n(GPU com fallback CPU via Crash Guard)"]
        CONV["Conversation\nsendMessageAsync() -> Flow"]
        BACK["NativeOnDeviceLlmBackend.stream()\n(Slot E14)"]
    end

    subgraph DOWNLOAD["Download Resiliente em Foreground"]
        WM["WorkManager (UniqueWork KEEP)"]
        WORKER["NativeModelDownloadWorker\n(CoroutineWorker + ForegroundInfo dataSync)"]
        NOTIF["NotificationChannel\nProgresso + Cancelamento"]
        FS["App Files Dir (.part -> SHA-256 -> .litertlm)"]
    end

    UI -->|"iniciar/cancelar download"| MGR
    MGR -->|"enqueueUniqueWork"| WM --> WORKER
    WORKER --> NOTIF
    WORKER -->|"HTTP Range 206 + SHA-256"| FS
    WM -.->|"WorkInfo progress/state"| MGR -.-> UI

    UI -->|"chat 2 fases"| BACK --> MGR
    MGR --> ENG --> CONV -.->|"Flow chunks"| BACK -.-> UI
```

### Contratos & Isolamento
- **API pública preservada:** `NativeLlmManager` mantém `installStates`, `activeModelId`, `hfToken`, `isRunningInference`, `startDownload(modelId)`, `cancelDownload(modelId)`, `generateNativeResponse(...)` e adiciona `streamNativeResponse(systemInstruction, prompt, temperature, onDelta): Result<Pair<String, String>>`.
- **Slot da E14 preenchido:** `NativeOnDeviceLlmBackend.stream(...)` sobrescreve o método default de `LlmBackend` chamando `NativeLlmManager.streamNativeResponse(...)`, habilitando streaming real também no modo 100% offline!
- **Manifest (`AndroidManifest.xml`):**
  - Adicionar `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` e `POST_NOTIFICATIONS`.
  - Declarar `<service android:name="androidx.work.impl.foreground.SystemForegroundService" android:foregroundServiceType="dataSync" tools:node="merge" />`.
- **Migrations de banco Room:** 0 migrations (nenhuma alteração no banco de dados).
- **Plano de reversão:** revert do commit único de E15 ou retorno à tag `v1.6.0` (`e14-fechada`), sem impacto em dados persistidos (os arquivos `.litertlm` no diretório `filesDir/native_llms` permanecem 100% compatíveis).

---

## 4. Threat Model (STRIDE) & Mitigações

| Ameaça (STRIDE) | Fronteira | Mitigação Obrigatória |
| :--- | :--- | :--- |
| **Information Disclosure** | Token Hugging Face passado ao `WorkManager` | **NUNCA** colocar `hfToken` em `Data` (`inputData`) do `WorkManager` (que persiste em SQLite sem criptografia). O Worker lê o token sob demanda via `NativeLlmManager.getInstance(applicationContext).hfToken.value` (descriptografado em memória pelo `SecretCipher`). |
| **Tampering** | Download retomado via HTTP `Range` | Verificação obrigatória de integridade **SHA-256** (`lfs.oid`) antes do rename atômico `.part` → `.litertlm`; falha apaga `.part`. |
| **Denial of Service (DoS / OOM / Crash Loop GPU)** | Inicialização nativa do `Engine` LiteRT-LM | Preservar `gpu_init_in_progress` síncrono (`commit()`) antes de `Engine(GPU).initialize()` → fallback automático para `Backend.CPU` se crashar; `onTrimMemory` fecha `Engine` sob `engineMutex`; checagem prévia de espaço livre em disco no Worker. |
| **Elevation / Android 14+ Crash** | Promoção para Foreground Service | Uso obrigatório de `ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC` em `Build.VERSION.SDK_INT >= 34` + captura segura de `ForegroundServiceStartNotAllowedException` degradando para execução em background normal se a permissão/restrição do SO impedir promoção. |

---

## 5. Requisitos & Matriz de Rastreabilidade

| ID | Requisito | Critério de Aceite Verificável | Teste Alvo |
| :--- | :--- | :--- | :--- |
| **RF-23** | Migração `mediapipe-tasks-genai` → `litertlm-android` + streaming on-device | Dependência `mediapipe-tasks-genai` removida de `app/build.gradle.kts`; `NativeLlmManager` usa `Engine`/`Conversation`/`sendMessageAsync` com 0 warnings de `LlmInference deprecated`; `NativeOnDeviceLlmBackend.stream` emite chunks progressivos. | `LiteRtAndWorkManagerE15Test` + `:app:compileDebugKotlin` |
| **RF-24** | Downloads resilientes via `WorkManager` foreground (`dataSync`) | `NativeModelDownloadWorker` executa download com `ForegroundInfo(dataSync)`, retomada `Range 206`, validação SHA-256 e nunca grava `hfToken` em `WorkManager` `Data`; `cancelDownload` cancela a work única. | `LiteRtAndWorkManagerE15Test` (`TestListenableWorkerBuilder` / `WorkManagerTestInitHelper`) |
| **RNF-11** | Preservação integral de E12 + Design + Regressão E8–E14 | GPU Crash Guard, `onTrimMemory`, `scripts/check_design.sh` = 0 violações, todas as suítes E8–E14 + E15 verdes (sem compilar APK). | Regressão completa |

---

## 6. Decomposição em Tarefas (≤ 1 commit cada)

1. **T1 — Dependências & Manifest (`gradle/libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml`):**
   - Substituir `mediapipe-tasks-genai` por `litertlm-android` (versão fixa verificada) e adicionar `androidx.work:work-runtime-ktx:2.12.0` + `work-testing:2.12.0`.
   - Declarar permissões `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS` e `SystemForegroundService` com `foregroundServiceType="dataSync"`.
2. **T2 — Migração do Motor On-Device (`NativeLlmManager.kt` + `LlmBackendArchitecture.kt`):**
   - Trocar `LlmInference` por `Engine`/`EngineConfig`/`Conversation` (`Backend.GPU` / `Backend.CPU`), mantendo GPU Crash Guard, `onTrimMemory`, `engineMutex` e `AtomicInteger`.
   - Implementar `streamNativeResponse(...)` usando `conversation.sendMessageAsync(...)` e plugar em `NativeOnDeviceLlmBackend.stream(...)`.
3. **T3 — Worker de Download em Foreground (`NativeModelDownloadWorker.kt` + integração em `NativeLlmManager.kt`):**
   - Criar `NativeModelDownloadWorker : CoroutineWorker` com `ForegroundInfo` (`dataSync`), notificação de progresso, leitura segura do `hfToken` em memória (nunca em `inputData`), retomada HTTP `Range` e validação SHA-256.
   - Integrar `WorkManager.enqueueUniqueWork(..., ExistingWorkPolicy.KEEP, ...)` e observação de `WorkInfo` em `NativeLlmManager`.
4. **T4 — Suíte de Testes `LiteRtAndWorkManagerE15Test.kt` + `/check`:**
   - Testar `NativeModelDownloadWorker` (progresso, `Range`, SHA-256, ausência de `hfToken` em `Data`, cancelamento), `NativeOnDeviceLlmBackend.stream`, `check_design.sh` e regressão completa E8–E14 (sem compilar APK).
