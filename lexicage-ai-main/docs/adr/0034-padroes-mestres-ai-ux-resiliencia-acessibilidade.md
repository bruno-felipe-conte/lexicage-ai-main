# ADR 0034 — Curadoria e Adoção dos Padrões Mestres de Experiência, IA Nativa, Acessibilidade Sensorial e Resiliência (`E43`)

- **Status:** Aceito e Implementado (`e43-fechada`)
- **Data:** 28/11/2026
- **Requisitos:** `RF-92`, `RF-93`, `RF-94`, `RF-95`, `RF-96`, `RNF-35`

## Contexto
Foi apresentado um **Catálogo Mestre de 13 áreas** (Estados da UI, UX para IA, Tipografia/Hierarquia, Gestos/Haptics, Teclado, Offline-First, Recuperação de Erros, Estado/Memória, Mídia/Áudio, Onboarding, Micro-Copy, Retenção Saudável e Antipadrões), regido por **8 Diretrizes Gerais** (Utilidade, Proporcionalidade, Acessibilidade, Persistência, Observabilidade, Consistência, Velocidade Real e Retenção Ética).

Grande parte dos padrões já existe de forma madura no LexiCage AI (ex.: `LexiEmptyState`, `Retry-After` com backoff e jitter, `barge-in < 100ms`, cache L1/L2, `Modifier.intentPrefetch`, `Optimistic UI`, `StudyRhythmRepository` não-punitivo e `Local-First` via Room v9 + FTS4). Entretanto, a auditoria do código real identificou lacunas concretas de alto impacto na experiência cotidiana no Android.

## Opções Avaliadas
1. **Opção 1 — Implementar indiscriminadamente todos os itens dos 13 catálogos:** incluiria `IndexedDB`, `Web Workers`, `AVIF`, `Command Palette (Ctrl+K)`, `CRDT` e `Branching Conversation` em árvore no Room. Rejeitada por violar o **Princípio da Proporcionalidade**, **YAGNI** e introduzir complexidade web/desktop incompatível com Android Compose local-first.
2. **Opção 2 — Curadoria Android-First de Alto Retorno sem Migrations (`E43` ⭐):** extrair os padrões que resolvem dores reais no LexiCage AI mantendo `0` migrations Room e `0` novas dependências Gradle, encapsulando preocupações transversais de sensorialidade/rede/rascunho no módulo isolado `com.example.ui.ux`.

## Decisão Arquitetural
Adotar a **Opção 2 (`E43`)**:

1. **Controle Nativo de IA (`RF-92`):** implementar `stopGeneration()` cooperativo (Coroutine + `GgufInferenceEngine.cancelGeneration()` + `SpeechManager.stopAll()`), preservação de resposta parcial no Room, `regenerateLastResponse()` e `editAndResubmitLastUserMessage()` idempotentes em `BaseViewModel`/`ChatRepository`/`ConversaScreen`.
2. **Transparência & Rascunho Local (`RF-93`):** permitir excluir temporariamente o documento ativo do próximo turno via seletor no chip de contexto e adicionar `ChatDraftStore` (`Automatic Draft Recovery` por `conversaId` com limpeza no envio e em `wipeAllDataSafely()`).
3. **Acessibilidade Sensorial & Precisão Tipográfica (`RF-94`):** criar o pacote `com.example.ui.ux` com `ReducedMotionProvider` (`Settings.Global.ANIMATOR_DURATION_SCALE` + opt-in/opt-out em Ajustes) e `LexiHaptics` (complementar, nunca canal único), além de `fontFeatureSettings = "tnum"` nos contadores numéricos.
4. **Resiliência & Rastreabilidade (`RF-95`):** adicionar `ConnectivityStatusObserver` (pílula discreta offline sem bloqueio local), `LlmCircuitBreaker` leve por `backendId` (`3` falhas `5xx`/rede/timeout → aberto `30s` → `HALF_OPEN`) e `correlationId` propagado para `AppErrorReporter`/`AppMetricsTracker`.
5. **Retenção Ética (`RF-96`):** respeitar `Quiet Hours` (`22h–07h`) no `DailyStudyReminderWorker` e exibir banner dispensável `gentle_reengagement_banner` após $\ge 3$ dias de pausa sem mensagens de culpa.
6. **Descartes Explícitos (Web/Desktop/YAGNI):** `IndexedDB`, `Web Workers`, `AVIF`/`<picture>`, `URL as State`, `AudioWorklet`, `Ctrl+K`/hover-only (já descartado no `ADR 0031`), `CRDT`/`Multi-Tenant` e `Branching Conversation` em árvore no Room.

## Consequências
- **Positivas:** o app ganha controle total sobre geração de IA, acessibilidade para usuários sensíveis a movimento, proteção contra perda de texto digitado no chat, proteção contra cascatas de falha de APIs externas e retenção ainda mais respeitosa — tudo sem migrations Room nem novas dependências externas.
- **Cuidados:** manter `Modifier.lexiClarityMask()` em todos os campos ligados ao `ChatDraftStore` e assegurar que `LlmCircuitBreaker` nunca abra para erros de cliente (`HTTP 400/401/403`), evitando falsos bloqueios após correção de API key pelo usuário.
