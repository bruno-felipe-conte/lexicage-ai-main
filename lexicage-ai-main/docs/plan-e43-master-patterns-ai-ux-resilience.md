# Plano de Execução da Etapa 43 (`E43`): Catálogo Mestre de Padrões Essenciais (IA Nativa, Acessibilidade Sensorial, Resiliência & Retenção Ética)

> **Fase:** `/auto-process` concluído (`P → D → C → A`)  
> **Status:** Fechado (`e43-fechada`, `PENDENTE-E43-01 = Opção A ⭐`, `PENDENTE-E43-02 = Opção A ⭐`)  
> **Dependências:** `e41-fechada` (`98903eb`) + `e42-fechada` (`5817dd7`)  
> **ADR de Referência:** [`docs/adr/0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md`](adr/0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md)  
> **Requisitos Cobertos:** `RF-92`, `RF-93`, `RF-94`, `RF-95`, `RF-96`, `RNF-35`  
> **Decisões Confirmadas (⭐):** `PENDENTE-E43-01 = Opção A ⭐` e `PENDENTE-E43-02 = Opção A ⭐`

---

## 1. Fontes Oficiais & Stack Confirmada (`gradle/libs.versions.toml`)

- **Kotlin `2.2.10` & Coroutines `1.10.2`:** cancelamento cooperativo via `Job.cancel()` / `CancellationException`, preservação de estado parcial e `compareAndSet` para idempotência ([kotlinlang.org/docs/cancellation-and-timeouts.html](https://kotlinlang.org/docs/cancellation-and-timeouts.html)).
- **Jetpack Compose BOM `2024.09.00`:** `CompositionLocalProvider` (`LocalReducedMotion`), `LocalHapticFeedback` / `HapticFeedbackConstants` (`View.performHapticFeedback`) e tipografia tabular `fontFeatureSettings = "tnum"` ([developer.android.com/develop/ui/compose/designsystems/custom](https://developer.android.com/develop/ui/compose/designsystems/custom)).
- **Android Platform (`compileSdk 36`, `minSdk 24`):**
  - `Settings.Global.ANIMATOR_DURATION_SCALE` para detectar preferência global de movimento reduzido do sistema ([developer.android.com/reference/android/provider/Settings.Global#ANIMATOR_DURATION_SCALE](https://developer.android.com/reference/android/provider/Settings.Global#ANIMATOR_DURATION_SCALE)).
  - `ConnectivityManager.registerDefaultNetworkCallback` (`minSdk 24+`) para detecção reativa de conectividade offline sem polling ([developer.android.com/training/monitoring-device-state/connectivity-status-type](https://developer.android.com/training/monitoring-device-state/connectivity-status-type)).
- **AndroidX WorkManager `2.12.0` & OkHttp `4.10.0`:** lembretes opt-in no `DailyStudyReminderWorker` e proteção de backend no `LlmBackendArchitecture` (`0` novas dependências Gradle, `0` migrations Room no schema v9).

---

## 2. Auditoria dos 13 Catálogos contra o Código Real do LexiCage AI

| Catálogo | O que já existe (Real no Repositório) | Gaps Prioritários Atacados em `E43` | Descartado por Proporcionalidade / Android-First |
| :--- | :--- | :--- | :--- |
| **1. Os 5 Estados da UI** | `LexiEmptyState` (`LexiDesignComponents.kt`), `ImportUiState`, loading por contexto, `LexiUndoBanner`, `ErrorDetail on Demand` (`Ver Causa`), modo degradado offline. | Preservar resposta parcial da IA ao interromper/falhar; `Automatic Draft Recovery` no Chat (`ChatDraftStore`). | Skeleton/spinner global bloqueante, modal stacking. |
| **2. UX para IA Nativa** | Streaming 2 fases, `ContextPackBuilder` com 3 níveis de grounding, `chat_active_document_pill`, `barge-in < 100ms` (`E42`), `retryLastTurn`. | **Stop Generation**, **Partial Response Preservation**, **Regenerate with Context**, **Edit & Resubmit**, **Context Scope + Exclusion** no próximo turno. | `Branching Conversation` em árvore no Room e `Artifact Synchronization` multi-pane web (YAGNI; 0 migrations). |
| **3. Tipografia & Hierarquia** | `LexiFonts` (`Lora`, `Plus Jakarta Sans`, `JetBrains Mono`), 6 temas validados (`ThemeContrastAccessibilityTest >= 4.5:1`), `Scale` calma (`E38`). | **`fontFeatureSettings = "tnum"`** em métricas/contadores (`Numerical Alignment`) + **`Reduced Motion Support`** respeitando `ANIMATOR_DURATION_SCALE` e preferência do usuário. | Regras CSS de navegador. |
| **4. Gestos, Toque & Haptics** | Alvos $\ge 48\,\text{dp}$ (WCAG 2.2 AA), `bouncingClickable`, `DrawingCanvas` com rejeição de palma, `Modifier.intentPrefetch` (`E41`). | **Módulo `LexiHaptics`** (`Light`, `Medium`, `Success`, `Error`, `Selection`) respeitando preferência do sistema e toggle opt-out em Ajustes. | Gestos secretos sem alternativa por botão (anti-padrão). |
| **5. Teclado & Power Users** | Semântica TalkBack e foco Compose base. | Manter ordem lógica de foco e acessibilidade em novos controles de Stop/Regenerate/Edit/Scope. | `Command Palette (Ctrl+K)`, `Hover-only`, `Roving Tabindex` desktop/web (descartado em `ADR 0031`). |
| **6. Arquitetura Offline-First** | Room v9 + FTS4, `TtsDiskCache` + `TtsAudioCache` L1/L2, `OfflineDigitalInkOcrService`, `llama.cpp v1.0.0`, `PiperOfflineEngine`. | **Discreet Offline Indicator** reativo (`ConnectivityStatusObserver` + `offline_status_pill`) quando sem rede. | `IndexedDB`, `CRDT`, fila de mutações remotas (o núcleo do app não possui servidor obrigatório de sync). |
| **7. Recuperação de Erros** | `Retry-After` + backoff com jitter (`LlmBackendArchitecture`, `GoogleDocsApiClient`), `FallbackChain`, `ApiHealthDiagnostic`, `WritingLabViewModel` rascunho local. | **`LlmCircuitBreaker`** (`CLOSED`/`OPEN`/`HALF_OPEN`), **`correlationId`** propagado fim-a-fim e **`ChatDraftStore`** persistido por sessão. | Loops infinitos de retentativa em erro `400`/`401`/`403`. |
| **8. Estado & Memória** | `Single Source of Truth` via Room `Flow` + `StateFlow`, `Bounded Cache` L1 RAM (`4 MB` TTS / `64` lemas `E41`), estado granular (`E41`). | Encapsular `activeGenerationJob`, `chatDrafts` e `connectivity` com cleanup determinístico em `onCleared()` / `wipeAllDataSafely()`. | `URL as State`, `Multi-Tenant Cache Keys` (app single-user local-first). |
| **9. Mídia & Áudio** | `HybridTtsRouter` 3 camadas + `UnifiedAudioPlayer` (`Channel(2)`, `AudioFocus`, barge-in), `SpeechFormatter`, `SentenceStreamBuffer` (`E42`). | Integrar `Audio` cancel + `Stop Generation` de texto em uma ação coordenada sem vazar streams. | `AVIF`/`<picture>`, `Web Workers`, `AudioWorklet`, chunked video upload (web-only). |
| **10. Onboarding Progressivo** | Início calmo com documento exemplo *Il Gattopardo*, abertura limpa do chat (`E39`), `Just-in-Time` na Escrita e Conversa. | Manter zero tutoriais forçados e zero cadastro obrigatório. | Fluxos de onboarding multi-tela bloqueantes. |
| **11. Micro-Copy & Tom de Voz** | Rótulos orientados a ação (`LexiMicroInteractions`), contadores tardios `75%`, persona calorosa de amigo (`E39`/`E41`), sem culpa em falhas. | Cópias objetivas em Stop/Regenerar/Excluir Fonte/Modo Offline/Retomada gentil (PT/IT sincronizados). | Mensagens punitivas (*confirmshaming*) ou falsas confirmações. |
| **12. Progresso & Retenção Ética** | `StudyRhythmRepository` (meta semanal flexível + `studiedToday`), `DailyStudyReminderWorker` opt-in (`false` por padrão), `Pareto` + `Regra 3+2`. | **Quiet Hours (`22h–07h`)** no `DailyStudyReminderWorker` + **Re-Engagement Without Guilt** (`gentle_reengagement_banner` após $\ge 3$ dias sem estudo). | Streaks punitivas, notificações spam, urgência falsa. |
| **13. Antipadrões** | `check_design.sh` (`0` violações), sem banners falsos, sem bloqueio de Main Thread (`E41`), zero bancos de teste na UI. | Auditar que `Stop`, `Regenerate` e `Edit` sejam idempotentes e nunca criem `Layout Shift` ou duplicação no Room. | — |

---

## 3. Arquitetura Modular e Fluxo de Dados (`com.example.ui.ux`)

```mermaid
flowchart TD
    subgraph UI ["Camada UI & Acessibilidade Sensorial"]
        CONV["ConversaScreen<br/>(Stop / Regenerate / Edit / Context Chip / Draft / Offline Pill)"]
        AJUSTES["AjustesScreen<br/>(Toggles Reduced Motion, Haptics, Quiet Hours)"]
        UX_MOD["Módulo Novo: com.example.ui.ux (API Pública Única)<br/>ReducedMotionProvider · LexiHaptics · ConnectivityStatusObserver · ChatDraftStore"]
    end

    subgraph VM ["Orquestração & Estado (BaseViewModel)"]
        GEN_JOB["activeGenerationJob + Stop/Partial Preservation"]
        EDIT_REG["regenerateLastResponse() / editAndResubmitLastUserMessage()"]
        CTX_FILTER["excludeDocumentFromNextTurn (Context Scope)"]
        CORR["correlationId (UUID turno -> Diagnostics & Metrics)"]
    end

    subgraph RESILIENCE ["Resiliência & Retenção Ética (Core / Data)"]
        CB["LlmCircuitBreaker (CLOSED / OPEN 30s / HALF_OPEN)<br/>em LlmBackendArchitecture"]
        RHYTHM["StudyRhythmRepository + DailyStudyReminderWorker<br/>(Quiet Hours 22h-07h + Gentle Re-engagement >= 3d)"]
        DIAG["AppErrorReporter + AppMetricsTracker (correlationId)"]
    end

    CONV --> UX_MOD
    AJUSTES --> UX_MOD
    CONV --> VM
    UX_MOD --> VM
    VM --> CB
    VM --> RHYTHM
    CB --> DIAG
```

- **Regra de ouro (`módulo → core`):** novo pacote `com.example.ui.ux` com API pública enxuta (`ReducedMotionState`, `LocalReducedMotion`, `LexiHaptics`, `ConnectivityStatusObserver`, `ChatDraftStore`), dependência unidirecional `ui/screens → ui/ux → data`, `0` migrations Room e `0` novas dependências Gradle.
- **Slot de Extensão Previsto (`E44+`):** `LocalReducedMotion` e `LexiHaptics` ficam expostos via `CompositionLocal` e fachada estática para adoção direta nos 13 workspaces de plugins; `LlmCircuitBreaker` fica parametrizado por `backendId` para reutilização em futuros conectores externos.

---

## 4. Detalhamento Técnico por Requisito

1. **`RF-92` — Controle Nativo da Geração de IA (`Stop`, `Partial Preservation`, `Regenerate`, `Edit & Resubmit`):**
   - `BaseViewModel` mantém `activeGenerationJob: Job?` para o turno ativo.
   - `stopGeneration()` cancela `activeGenerationJob`, aciona `GgufInferenceEngine.cancelGeneration()` (se `NATIVE`), interrompe TTS em curso (`SpeechManager.stopAll()`), e se `_streamingReplyText.value` tiver conteúdo não vazio, persiste a resposta parcial no Room marcada com sufixo discreto ou `analysisStatus = "PARTIAL_INTERRUPTED"` (preservando o texto já gerado em vez de perdê-lo).
   - `regenerateLastResponse()` remove ou substitui o último turno `AI` da sessão e reenvia a última mensagem `USER` mantendo contexto atualizado e `skipUserInsert = true`.
   - `editAndResubmitLastUserMessage(editedText: String)` atualiza o texto da última mensagem `USER`, remove a resposta `AI` subsequente e gera nova resposta coerente (idempotente por `compareAndSet`).
   - Novos `testTag`s: `chat_stop_generation_button`, `ai_regenerate_button_${msg.id}`, `user_edit_resubmit_button_${msg.id}` (alvos $\ge 48\,\text{dp}$), mantendo 100% dos `testTag`s existentes.

2. **`RF-93` — Transparência & Exclusão Temporária de Contexto + Recuperação Automática de Rascunho:**
   - Tocar em `chat_active_document_pill` (ou ação rápida adjacente) abre seletor leve de **Escopo de Contexto** com opção de excluir temporariamente o documento apenas para o próximo turno (`excludeDocumentFromNextTurn = true`), exibindo indicador visual claro (`chat_context_excluded_chip`) sem desvincular o documento da sessão.
   - `ChatDraftStore` persiste automaticamente o rascunho digitado na Conversa por `conversaId` em `SharedPreferences` dedicado (debounce curto de persistência, leitura imediata ao trocar de aba/sessão ou reabrir após crash), limpa no envio confirmado e é integralmente apagado em `wipeAllDataSafely()`.

3. **`RF-94` — Acessibilidade Sensorial (`Reduced Motion`, `LexiHaptics`, Números Tabulares):**
   - `ReducedMotionProvider` combina `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` com preferência explícita do usuário em Ajustes; expõe `LocalReducedMotion` lido por `MotionUtils.kt` (`bouncingClickable`, `gentlePulse`, `LexiStaggeredReveal`) e animações de Waveform/Shimmer para substituir movimento contínuo por transições sutis/estáticas.
   - `LexiHaptics` encapsula `HapticFeedback` (`Light`, `Medium`, `Success`, `Error`, `Selection`) com verificação automática da preferência de vibração em Ajustes (nunca usado como único canal de estado).
   - Aplicar `fontFeatureSettings = "tnum"` nos contadores numéricos de `LexicoScreen` (contagem de palavras, meta diária, barras numéricas), `ConversaScreen` (`wordCountLabel`, contador tardio) e `StudyRhythm`.

4. **`RF-95` — Resiliência & Observabilidade (`ConnectivityStatusObserver`, `LlmCircuitBreaker`, `correlationId`):**
   - `ConnectivityStatusObserver` emite `StateFlow<Boolean>` via `ConnectivityManager.registerDefaultNetworkCallback` (com fallback seguro em Robolectric/API 24); `ConversaScreen` exibe `offline_status_pill` discreto quando offline sem bloquear histórico, áudio offline ou estudo local.
   - `LlmCircuitBreaker` por `backendId` (`CLOSED` → `OPEN` após `3` falhas consecutivas de rede/`5xx`/timeout, cooldown `30s`, `HALF_OPEN` após cooldown permitindo 1 sonda). Nunca contabiliza erros `400`/`401`/`403` do cliente.
   - Todo turno de chat gera um `correlationId` (UUID curto) propagado para `AppErrorReporter` (`metadata["correlationId"]`) e `AppMetricsTracker`, exibido na ficha expansível `"Ver Causa"` sem vazar PII.

5. **`RF-96` — Retenção Ética (`Quiet Hours` + `Re-Engagement Without Guilt`):**
   - `StudyRhythmRepository` passa a calcular `daysSinceLastStudy` e `quietHoursEnabled` (padrão `true`, `22h–07h`).
   - `DailyStudyReminderWorker` consulta o horário local antes de notificar e **silencia dentro do intervalo de Quiet Hours** (além de respeitar `reminderEnabled` e `studiedToday`).
   - Quando `daysSinceLastStudy >= 3`, `LexicoScreen` exibe `gentle_reengagement_banner` acolhedor e dispensável (ex.: *"Que bom te ver de volta — 1 revisão rápida já retoma seu ritmo"*), sem mensagens de culpa ou perda punitiva.

6. **`RNF-35` — Orçamento de Qualidade, Design System & Zero Regressão:**
   - Todos os alvos interativos $\ge 48\,\text{dp}$, contraste WCAG 2.2 AA nos 6 temas, `Modifier.lexiClarityMask()` preservado em campos de rascunho/chat, `0` violações em `scripts/check_design.sh`, `0` migrations Room e suíte completa `:app:testDebugUnitTest` + build Release R8 + Emulador verdes.

---

## 5. Tabela das 5 Fronteiras

| Fronteira | Definição no Contexto de `E43` |
| :--- | :--- |
| **Leitura** | `LocalReducedMotion` (RAM/Settings) + `ConnectivityStatusObserver` (`NetworkCallback` reativo) + `ChatDraftStore` (`SharedPreferences` por `conversaId`) sem I/O bloqueante na Main Thread. |
| **Tempo** | `Stop Generation` cancela coroutine + JNI + TTS em `< 100ms`; `LlmCircuitBreaker` evita esperas inúteis por `30s` quando provedor está fora; `Quiet Hours` avalia hora local antes da notificação. |
| **Estado** | Máquinas explícitas: geração (`Idle → Generating → PartialPreserved / Completed`), circuit breaker (`CLOSED → OPEN → HALF_OPEN`), escopo (`Included / ExcludedNextTurn`), rascunho (`Editing → ClearedOnSend`). |
| **Módulo** | Novo pacote isolado `com.example.ui.ux`; extensões cirúrgicas em `MotionUtils`, `LlmBackendArchitecture`, `BaseViewModel`, `ChatRepository`, `StudyRhythmRepository`, `DailyStudyReminderWorker`, `ConversaScreen`, `LexicoScreen` e `AjustesScreen`. |
| **Ciclo** | Coroutine de geração vinculada a `activeGenerationJob` com cleanup determinístico em `finally` + `viewModelScope`; callback de rede registrado com `DisposableEffect` / lifecycle do repositório sem leaks. |

---

## 6. Decomposição em Tarefas Atômicas (1 Commit Cada — Task List)

1. **T1 — Documentação, Contratos & Threat Model `E43`:** Consolidar `docs/plan-e43-master-patterns-ai-ux-resilience.md`, `docs/adr/0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md`, `docs/01-requisitos.md`, `docs/02-roadmap.md` e `docs/threat-model.md`.
   - *Critério de aceite:* Rastreabilidade `RF-92..RF-96` e `RNF-35` consistente em todos os documentos.
2. **T2 — Módulo `com.example.ui.ux`: `Reduced Motion`, `LexiHaptics` & Números Tabulares (`RF-94`):**
   - Criar `ReducedMotionProvider.kt` e `LexiHaptics.kt`; conectar `MotionUtils.kt`, Waveform/Shimmer e switches em `AjustesScreen.kt`; aplicar `fontFeatureSettings = "tnum"` em métricas numéricas de `LexicoScreen.kt` e `ConversaScreen.kt`.
   - *Critério de aceite:* Com `ReducedMotion` ativo, animações infinitas ficam estáticas; switches $\ge 48\,\text{dp}$ funcionais; testes unitários verdes.
3. **T3 — Controle Nativo de IA: `Stop Generation`, Resposta Parcial, `Regenerate` & `Edit & Resubmit` (`RF-92`):**
   - `activeGenerationJob` + `stopGeneration()` (com `GgufInferenceEngine.cancelGeneration()` + `SpeechManager.stopAll()` + preservação parcial no Room), `regenerateLastResponse()`, `editAndResubmitLastUserMessage()` em `BaseViewModel`/`ChatRepository` e botões na UI em `ConversaScreen.kt`.
   - *Critério de aceite:* Interrupção preserva texto parcial sem duplicar turno; regenerar e editar atualizam histórico corretamente de forma idempotente.
4. **T4 — Transparência/Exclusão de Contexto & `ChatDraftStore` (`RF-93`):**
   - Criar `ChatDraftStore.kt` com recuperação automática por `conversaId` e limpeza em envio + `wipeAllDataSafely()`; adicionar toggle de exclusão temporária do documento para o próximo turno (`excludeDocumentFromNextTurn`) e `chat_context_excluded_chip` em `ConversaScreen.kt`.
   - *Critério de aceite:* Rascunho sobrevive à recriação/troca de conversa; excluir contexto envia o turno sem `<documento_contexto>` e restaura no turno seguinte.
5. **T5 — Conectividade Discreta, `LlmCircuitBreaker`, `correlationId`, `Quiet Hours` & Retomada Gentil (`RF-95`, `RF-96`):**
   - `ConnectivityStatusObserver.kt` + `offline_status_pill`; `LlmCircuitBreaker` em `LlmBackendArchitecture.kt`; `correlationId` em `AppErrorReporter`/`AppMetricsTracker`; `Quiet Hours` (`22h–07h`) no `DailyStudyReminderWorker` e `gentle_reengagement_banner` ($\ge 3$ dias) no `LexicoScreen.kt`.
   - *Critério de aceite:* Circuit breaker abre após `3` falhas `5xx`/rede e fecha após sonda `HALF_OPEN`; nunca abre em `401`; notificação é suprimida durante `Quiet Hours`; banner aparece com $\ge 3$ dias de pausa.
6. **T6 — Verificação Completa & Fechamento (`RNF-35`):**
   - Criar `MasterPatternsE43Test.kt`, rodar `bash scripts/check_design.sh` (`0` violações), `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` e validação de smoke test no emulador Android, fechando com tag `e43-fechada`.
   - *Critério de aceite:* `0` violações de design, 100% da suíte verde e `0` crashes no emulador.

---

## 7. Dúvidas de Design para Confirmação (Antes de `/build`)

1. **`PENDENTE-E43-01` — O que fazer quando o usuário toca em "Parar Geração" antes de chegar qualquer palavra?**
   - **Opção A (Preservar parcial se houver texto; descartar silenciosamente se vazio ⭐):** se já houver texto parcial, salva no chat com selo discreto `"Interrompido"` e botão `"Continuar / Regenerar"`; se ainda estiver em `0` caracteres, apenas interrompe o shimmer e mantém a mensagem do usuário pronta para editar/reenviar.
     - *Justificativa ⭐:* Evita balões vazios poluindo a conversa e preserva trabalho útil quando já houve geração.
   - **Opção B (Sempre inserir balão `"Geração interrompida"` mesmo se vazio):** registra um turno vazio com aviso mesmo antes do 1º token.

2. **`PENDENTE-E43-02` — Intervalo padrão de `Quiet Hours` para o Lembrete Gentil de Estudo:**
   - **Opção A (`22h00 às 07h00` no fuso local do aparelho ⭐):** silencia lembretes noturnos automaticamente, configurável nos Ajustes.
     - *Justificativa ⭐:* Alinhado ao limite superior do seletor de horário já existente em `StudyRhythmRepository` (`coerceIn(6, 22)`).
   - **Opção B (`21h00 às 08h00`):** janela noturna estendida por padrão.
