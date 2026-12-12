# ADR 0011: Robustez On-Device — GPU Crash Guard, Concorrência Lock-Free, Resume/Range + SHA-256 e Gestão de Memória

> **Status:** Aprovado (Etapa 12 — E12)  
> **Data:** 21/11/2026  
> **Contexto:** Seção 5 da auditoria técnica (On-device MediaPipe / LiteRT).

---

## Decisões Tomadas

1. **Proteção contra crash nativo de GPU (`gpu_init_in_progress`):**
   - Flag síncrona (`commit()`) gravada em `SharedPreferences` antes de inicializar o backend GPU; se o processo morrer nativamente, na próxima inicialização o app vai direto para CPU sem loop de crash.
2. **Thread-safety e eliminação de races:**
   - `activeDownloadCalls`, `activeDownloadJobs`, `activeImportJobs` migrados para `ConcurrentHashMap`.
   - `_installStates` atualizado exclusivamente via `MutableStateFlow.update { ... }`.
   - Guarda atômica contra duplo clique em `startDownload`.
   - `_isRunningInference` controlado por `AtomicInteger` (`runningInferenceCount`).
3. **Downloads resilientes:**
   - Checagem de espaço livre em disco (`usableSpace`) antes de iniciar.
   - Suporte a retomada via header `Range: bytes=<offset>-` e `HTTP 206 Partial Content`.
   - `resolveBestLitertlmAsset` prioriza `spec.defaultFileName` na árvore Hugging Face e extrai `lfs.oid` (SHA-256) e tamanho esperado.
   - Validação de integridade SHA-256 e tamanho esperado antes de promover `.part` para `.litertlm`.
4. **Memória:**
   - Adicionados `onTrimMemory(level)` para liberar o engine sob pressão de RAM e `getTotalDeviceRamBytes()` via `ActivityManager.MemoryInfo`.
5. **Nota sobre migração Gradle `mediapipe-tasks-genai` → `litertlm-android`:**
   - Registrada como evolução dedicada em `docs/05-buracos.md` (`BUR-08`) para troca controlada de dependência externa.
