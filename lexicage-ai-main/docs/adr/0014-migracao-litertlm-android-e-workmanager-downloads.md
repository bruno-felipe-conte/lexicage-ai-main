# ADR 0014 — Migração de `mediapipe-tasks-genai` para `litertlm-android` e Downloads via `WorkManager` Foreground (`BUR-08`)

- **Status:** Aceito e Implementado (Etapa 15 — `e15-fechada`, `litertlm-android:0.16.1` compatível com Kotlin `2.2.10` + `work-runtime-ktx:2.12.0`)
- **Data:** 22/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

O módulo on-device (`NativeLlmManager`) ainda utiliza `com.google.mediapipe:tasks-genai:0.10.35`, cuja classe `LlmInference` está oficialmente depreciada pelo Google AI Edge, não expõe streaming nativo baseado em `Flow` integrado ao slot `LlmBackend.stream(...)` (ADR 0013) e executa downloads de modelos grandes (500 MB–2 GB) diretamente em coroutines acopladas ao processo, sujeitas a interrupção quando o app vai para segundo plano.

## Opções Consideradas

1. **Manter `mediapipe-tasks-genai` e apenas adicionar `WorkManager`:** resolve sobrevivência em background, mas mantém 9 warnings de depreciação e impede streaming on-device moderno com `Engine`/`Conversation`.
2. **⭐ Migrar para `com.google.ai.edge.litertlm:litertlm-android` + `androidx.work:work-runtime-ktx:2.12.0` (`dataSync`):**
   - Substitui `LlmInference` por `Engine`/`Conversation`/`sendMessageAsync`, conectando diretamente ao slot `NativeOnDeviceLlmBackend.stream(...)` previsto no ADR 0013.
   - Delega downloads de modelos ao `NativeModelDownloadWorker` (`CoroutineWorker` + `ForegroundInfo` com `FOREGROUND_SERVICE_TYPE_DATA_SYNC`), sem jamais serializar `hfToken` no `Data` do WorkManager.

## Decisão

Adotar a **Opção 2** (fechando o último buraco aberto `BUR-08` em `docs/05-buracos.md`).

## Consequências

- **Positivas:** elimina integralmente a dependência depreciada `mediapipe-tasks-genai`; habilita streaming real on-device; garante downloads resilientes em background/tela bloqueada compatíveis com Android 14–16 (`targetSdk = 36`).
- **Trade-offs:** adiciona `work-runtime-ktx:2.12.0` e permissões de serviço em primeiro plano (`FOREGROUND_SERVICE_DATA_SYNC` / `POST_NOTIFICATIONS`); requer validação das assinaturas exatas da versão publicada de `litertlm-android` durante o `/build`.
