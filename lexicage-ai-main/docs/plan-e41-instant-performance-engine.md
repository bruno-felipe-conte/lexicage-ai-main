# Plano de Execução da Etapa 41 (E41): Motor de Performance Instantânea, Espelho Bilíngue Nativo & Conexão Afetuosa com Conteúdo

> **Fase:** `/build` → `/check` → `/act` (Ciclo PDCA E41 Concluído)  
> **Status:** Concluída (`e41-fechada`)  
> **Dependência / Base Real:** `e42-fechada` (`5817dd7`) — integração direta de `SpeechManager.prefetchAudio()` com `HybridTtsRouter.prefetchSentence()` (`ADR 0033`)  
> **ADR de Referência:** [`docs/adr/0032-motor-performance-instantanea-e-fidelidade-tatil.md`](adr/0032-motor-performance-instantanea-e-fidelidade-tatil.md)  
> **Requisitos Cobertos:** `RF-81`, `RF-82`, `RF-83`, `RF-84`, `RF-85`, `RF-86`, `RNF-33`  
> **PENDENTES bloqueantes:** 0 (`Opções Recomendadas ⭐ aprovadas pelo usuário`)

---

## 1. Fontes Oficiais e Stack Confirmada (`gradle/libs.versions.toml`)

- **Kotlin `2.2.10`** & **Coroutines `1.10.2`** (`Dispatchers.Default` para cálculo CPU-bound e `Dispatchers.IO` para Room/disco).
- **Jetpack Compose BOM `2024.09.00`**:
  - *Compose Performance Best Practices* (deferimento de leituras para a fase de Draw via `Modifier.graphicsLayer {}`, `drawWithCache`, `derivedStateOf`, `contentType` em `LazyColumn` e `@Immutable`): [developer.android.com/develop/ui/compose/performance](https://developer.android.com/develop/ui/compose/performance)
  - *Pointer Input* (`Modifier.pointerInput`, `awaitPointerEventScope`, `PointerEventType.Press` em `PointerEventPass.Initial`): [developer.android.com/develop/ui/compose/touch-input/pointer-input](https://developer.android.com/develop/ui/compose/touch-input/pointer-input)
- **AndroidX Room `2.7.0` + KSP `2.3.5`**: queries parciais e projeções sem JOIN (`0` migrations no schema v9).
- **`android.util.LruCache`**: cache L1 em memória RAM com teto estrito em bytes (`0` novas dependências Gradle).

---

## 2. Auditoria do Catálogo de 17 Técnicas no Código Real

- **Já presentes no app:** Streaming em 2 fases (`ChatRepository.kt`), Máscara de latência (`MainActivity.kt` `fadeIn(120ms)`, `bouncingClickable`, `LexiBreathingStatusRow`), Local-First (`LexiCageDatabase` Room v9 + FTS4), Contenção de layout nativa (`LazyColumn`), Virtualização (`LazyColumn` com `key`), Delta updates SQL parciais já existentes (`LemaDao.updateFsrsReview`, `ChatDao.updateResumo`/`updateAnalysisStatus`).
- **Não aplicável (YAGNI):** BlurHash/LQIP (o app é 100% tipográfico/editorial sem feed de fotos remotas; o equivalente visual já é `ConversaShimmerResultCard`/`lexiShimmer`).
- **Gargalos reais atacados em E41:**
  1. Coleta de 37 `StateFlow`s na raiz `LexiCageApp` (`MainActivity.kt`) e `textInput` na raiz de `ConversaScreen.kt` causando recomposições em cascata.
  2. Cálculo síncrono de Pareto na Main Thread a cada tecla em `WritingLabViewModel.updateDraftText`.
  3. Ausência de L1 RAM em `TtsAudioCache` e `LemmaCacheManager`, I/O síncrono de `MediaPlayer`/disco em `SpeechManager.speak()` e persistência JSONL síncrona em `AppMetricsTracker`.
  4. `reviewLemmaWithFsrs` usando `getLemaComVariacoesById` (JOIN desnecessário de variações).
  5. Falta de Optimistic UI no `QuickReviewBanner` e no envio imediato de mensagem do chat, falta de prefetch tátil (`PointerEventType.Press`), animações de Waveform/barra de leitura/shimmer fora de `graphicsLayer`/`drawWithCache`, ausência de janela progressiva (75% scroll) + `contentType` no Léxico e ausência de cache SWR para modelos Gemini.

---

## 3. Arquitetura Modular e Fluxo de Dados

```mermaid
flowchart TD
    subgraph UI ["Camada UI Granular (Main Thread < 8ms/frame)"]
        APP["LexiCageApp Shell<br/>(só chrome + tab ativa)"]
        CHAT_LIST["ChatMessagesList<br/>(streaming isolado no nó folha)"]
        CHAT_INPUT["ChatInputBar<br/>(textInput isolado)"]
        LEX_LIST["LexicoScreen LazyColumn<br/>(contentType + janela 75% scroll)"]
        GPU["Animações GPU-Only<br/>(graphicsLayer / drawWithCache)"]
    end

    subgraph PERF ["Módulo Novo: com.example.ui.perf (API Pública Única)"]
        INTENT["Modifier.intentPrefetch<br/>(PointerEventType.Press)"]
        OPT_QUEUE["OptimisticQueueController<br/>(fila 0ms + rollback em erro)"]
        WINDOW["ProgressiveWindowState<br/>(scroll 75%)"]
    end

    subgraph DATA ["Camada de Dados & Cache (Dispatchers.IO / Default)"]
        L1_TTS["TtsAudioCache L1 RAM (LruCache 4MB)<br/>-> L2 Disco (20MB) -> TTS"]
        L1_LEMMA["LemmaCacheManager L1 RAM<br/>-> L2 Room"]
        SWR["GeminiModelsCache (SWR + TTL)"]
        PARETO["WritingLabViewModel<br/>(debounce 200ms em Default)"]
        ROOM["Room SQLite (getLemaById leve +<br/>updateFsrsReview parcial)"]
        METRICS["AppMetricsTracker<br/>(persistência assíncrona em IO)"]
    end

    APP --> CHAT_LIST
    APP --> CHAT_INPUT
    APP --> LEX_LIST
    INTENT -->|press down 80-130ms antes| L1_TTS
    OPT_QUEUE -->|frame 0| LEX_LIST
    OPT_QUEUE -->|IO + rollback se erro| ROOM
    CHAT_INPUT -->|bolha otimista 0ms| CHAT_LIST
    WINDOW -->|75% visível| LEX_LIST
    PARETO -->|recalcula fora da UI thread| ROOM
    LEX_LIST --> GPU
    CHAT_LIST --> GPU
    OPT_QUEUE -.->|telemetria local| METRICS
```

- **Código aberto para novas partes:** novo pacote `com.example.ui.perf` expondo fachada pública única (`IntentPrefetchModifier`, `OptimisticQueueController`, `ProgressiveWindowState`), dependência unidirecional `ui/screens → ui/perf → data`, `0` migrations Room (preserva schema v9), `0` novas dependências Gradle.
- **Slot de extensão previsto (`E42+`):** `Modifier.intentPrefetch` preparado para pré-aquecimento de navegação de workspaces de plugins e pré-carregamento de contexto RAG de documentos.

---

## 4. Detalhamento Técnico por Requisito

1. **`RF-81` — Optimistic UI no FSRS & Envio de Chat:**
   - `QuickReviewBanner` (`LexicoScreen.kt`): ao clicar em `Errei`, `Lembrei` ou `Fácil`, o card avança no frame 0 (bloqueando duplo clique via `OptimisticQueueController`), enquanto `VocabularyRepository.reviewLemmaWithFsrs` roda em `Dispatchers.IO`. Em erro atípico de I/O, reverte a fila local e emite feedback não-bloqueante.
   - Envio de mensagem (`BaseViewModel.sendMessage` + `ConversaScreen.kt`): exibe bolha otimista do usuário imediatamente antes da confirmação no SQLite e reconcilia por UUID único com o `Flow` do Room sem duplicar mensagens.
2. **`RF-82` — Prefetch Tátil (`PointerEventType.Press`) + Cache L1/L2:**
   - `Modifier.intentPrefetch` em `com.example.ui.perf` observa `PointerEventType.Press` em `PointerEventPass.Initial` sem consumir o gesto e dispara `SpeechManager.prefetchAudio(text)` nos botões 🔊 (`ConversaScreen.kt`, `LexicoScreen.kt`, `QuickReviewBanner.kt`) com deduplicação/throttle.
   - `TtsAudioCache` recebe L1 `LruCache` em RAM (4 MB) acima do L2 em disco (20 MB), e `LemmaCacheManager` recebe camada L1 em RAM acima do Room; leitura/preparo de `MediaPlayer` e disco saem da Main Thread (`Dispatchers.IO`).
3. **`RF-83` — Estado Granular & Eliminação de Trabalho na Main Thread:**
   - Extrair `ChatInputBar` isolado em `ConversaScreen.kt` para que `textInput` não recomponha `LazyColumn` de mensagens.
   - Delegar coleta de fluxos de `WritingLabViewModel`, `streamingReply` e memoizar `savedLemmaWords` em `MainActivity.kt`; memoizar contadores `nicheCount`/`masteredCount` em `LexicoScreen.kt`.
   - Aplicar debounce de `200ms` em `Dispatchers.Default` no cálculo de Pareto em `WritingLabViewModel.updateDraftText` (mantendo `_draftText` síncrono para digitação imediata).
   - Adicionar `LemaDao.getLemaById(id: String): Lema?` sem JOIN de variações e usá-lo em `VocabularyRepository.reviewLemmaWithFsrs` (mantendo o `updateFsrsReview` parcial já existente).
   - Mover a persistência JSONL de `AppMetricsTracker.kt` para `Dispatchers.IO`.
4. **`RF-84` — Animações Exclusivas de GPU (`graphicsLayer`), Scroll Progressivo & SWR:**
   - Migrar barras do Waveform em `ConversaScreen.kt` para `Modifier.graphicsLayer { scaleY = barScale }`, barra de leitura em `LexicoScreen.kt` para `Modifier.graphicsLayer { scaleX = readingProgress; transformOrigin = TransformOrigin(0f, 0.5f) }`, `lexiShimmer` em `MotionUtils.kt` para `Modifier.drawWithCache`, e transições do espelho bilíngue para `graphicsLayer` sem relayout.
   - Adicionar `contentType` nos itens de `LexicoScreen.kt` e `ProgressiveWindowState` (janela progressiva com pré-carregamento aos 75% da rolagem).
   - Persistir catálogo de modelos Gemini com TTL (Stale-While-Revalidate) em `BaseViewModel.kt`.
5. **`RF-85` — Espelho Bilíngue Nativo Integrado com Áudio Inline por Bloco:**
   - Em `AiMessageTextContent` (`ConversaScreen.kt`), estruturar cada bloco de mensagem do tutor exatamente conforme a referência aprovada:
     - Linha superior: texto na língua de estudo (Lora Serif) acompanhado de ícone de áudio 🔊 inline com `intentPrefetch` por toque para pronúncia isolada daquela frase específica.
     - Divisória sutil e elegante (`border.copy(alpha = 0.55f)`).
     - Linha inferior: tradução espelhada direta em português, em itálico e cor secundária (`textSecondary`).
6. **`RF-86` — Início Desimpedido & Persona Amigo com Novidades:**
   - Em sessões novas ou sem mensagens, manter a tela calma e limpa, com foco exclusivo na barra inferior elástica e botão de microfone (sem saudações protocolares robóticas).
   - No 1º turno com documento ativo importado, a instrução de sistema contextualiza a resposta da IA como dois amigos se encontrando com novidades sobre aquela leitura, puxando ganchos instigantes de `<documento_contexto>`.
7. **`RNF-33` — Orçamento 60/120 FPS, Design System & Zero Regressão:**
   - Alvos de toque $\ge 48\,\text{dp}$, modelos `@Immutable`, 6 temas, `Modifier.lexiClarityMask()`, todos os `testTag` preservados, `bash scripts/check_design.sh` = `0` violações e suíte `./gradlew :app:testDebugUnitTest` 100% verde.

---

## 5. Tabela das 5 Fronteiras

| Fronteira | Definição no Contexto de E41 |
| :--- | :--- |
| **Leitura** | L1 RAM (`LruCache` TTS 4 MB / `LemmaCacheManager` / `StateFlow` SWR) → L2 Room/disco em `Dispatchers.IO` → L3 rede apenas sob TTL expirado ou cache miss. |
| **Tempo** | Frame 0 (`< 8ms` em 120Hz) para cliques otimistas e digitação; `200ms` debounce no Pareto da Escrita; pré-aquecimento TTS nos `80–130ms` entre `Press` e `Release`. |
| **Estado** | Estado otimista local com reconciliação por UUID (sem duplicação de bolha de chat nem perda de card FSRS) e rollback explícito + aviso se Room falhar. |
| **Módulo** | Novo `com.example.ui.perf` isolado; mudanças cirúrgicas em `TtsAudioCache`, `LemmaCacheManager`, `SpeechManager`, `LemaDao`, `WritingLabViewModel`, `BaseViewModel`, `MainActivity`, `ConversaScreen`, `LexicoScreen` e `MotionUtils`. |
| **Ciclo** | Coroutines de persistência vinculadas a `viewModelScope` / `SupervisorJob` (não cancelam ao fechar modal/aba); prefetches cancelam ao sair da composição (`pointerInput` scope). |

---

## 6. Threat Model (STRIDE + MASVS)

| Ameaça (STRIDE) | Risco Concreto | Mitigação Arquitetural |
| :--- | :--- | :--- |
| **Spoofing / Injection** | Injeção em queries Room ou adulteração de modelos | `getLemaById` e `updateFsrsReview` 100% parametrizados em tempo de compilação pelo Room/KSP; SWR de modelos Gemini armazena apenas IDs públicos (nunca API keys). |
| **Tampering** | Duplicação de mensagem no chat ou perda de revisão FSRS em falha de I/O | Reconciliação otimista por UUID único; falha de persistência FSRS reverte fila local e reporta via `AppErrorReporter`. |
| **Information Disclosure** | Vazamento de dados em caches L1/RAM ou logs | Cache L1 RAM limitado a 4 MB e limpo em `wipeAllDataSafely()`/`clearCache()`; `Modifier.lexiClarityMask()` preservado em `conversa_text_input`. |
| **Denial of Service (Jank / OOM)** | Crescimento ilimitado de RAM, rajada de TTS no scroll ou recomposição em cascata | `LruCache` com teto estrito em bytes; `prefetchAudio` com deduplicação/throttle; estado granular nos nós folha e debounce `200ms` em `Dispatchers.Default`. |
| **Repudiation** | Perda ou bloqueio por telemetria de eventos de estudo | Latências de interação otimista e cache hit/miss registradas em `AppMetricsTracker` persistido assincronamente em `Dispatchers.IO`. |

---

## 7. Decomposição de Tarefas (Atômicas / 1 Commit Cada)

1. **T1 — Docs & Contrato E41:** Consolidar `docs/plan-e41-instant-performance-engine.md`, `docs/adr/0032-motor-performance-instantanea-e-fidelidade-tatil.md`, `docs/01-requisitos.md` e `docs/02-roadmap.md` com o plano real auditado.
   - *Critério de aceite:* Rastreabilidade `RF-81..RF-84` e `RNF-33` consistente em todos os docs, sem referências a arquivos/métodos inexistentes.
2. **T2 — Cache em Camadas L1/L2, Query Leve & I/O Fora da Main Thread:**
   - L1 `LruCache` (4 MB) em `TtsAudioCache.kt` e L1 em `LemmaCacheManager.kt`; `prefetchAudio(text)` não-intrusivo e lookup/preparo em `Dispatchers.IO` em `SpeechManager.kt`; `LemaDao.getLemaById` sem JOIN em `VocabularyRepository.reviewLemmaWithFsrs`; escrita JSONL de `AppMetricsTracker.kt` em `Dispatchers.IO`; SWR com TTL para modelos Gemini em `BaseViewModel.kt`.
   - *Critério de aceite:* L1 hit retorna sem tocar disco; `reviewLemmaWithFsrs` sem JOIN; `AppMetricsTracker` não bloqueia UI thread; testes unitários verdes.
3. **T3 — Estado Granular & Debounce na Escrita (`RF-83`):**
   - Debounce `200ms` + `Dispatchers.Default` no Pareto de `WritingLabViewModel.updateDraftText` (mantendo `_draftText` síncrono); extrair `ChatInputBar` isolado em `ConversaScreen.kt`; isolar coleta de `WritingLabViewModel`, `streamingReply` e memoizar `savedLemmaWords` em `MainActivity.kt`; memoizar `nicheCount`/`masteredCount` em `LexicoScreen.kt`.
   - *Critério de aceite:* Digitar no chat não recompõe `LazyColumn` de mensagens; digitar na Escrita não roda `ParetoCalculator` na Main Thread; todos os `testTag`s preservados.
4. **T4 — Módulo `com.example.ui.perf`: Prefetch por Intenção & Optimistic UI (`RF-81`, `RF-82`):**
   - Criar `Modifier.intentPrefetch` (`PointerEventType.Press` em `PointerEventPass.Initial` sem consumir gesto) ligado aos botões 🔊 de `ConversaScreen`, `LexicoScreen` e `QuickReviewBanner`.
   - Implementar `OptimisticQueueController` no `QuickReviewBanner` (avanço frame 0, bloqueio de duplo clique, rollback em erro) e bolha otimista imediata no envio de mensagem (`BaseViewModel` + `ConversaScreen`) com reconciliação por UUID.
   - *Critério de aceite:* Clique em `Errei`/`Lembrei`/`Fácil` avança no frame 0; envio de mensagem aparece instantaneamente e reconcilia sem duplicar; `Press` dispara `prefetchAudio` antes do `Release`.
5. **T5 — Espelho Bilíngue Nativo com Áudio Inline, Início Desimpedido & Animações GPU-Only (`RF-84`, `RF-85`, `RF-86`):**
   - Renderizar em `AiMessageTextContent` cada bloco com: texto na língua de estudo (Lora Serif) + ícone de áudio 🔊 inline com `intentPrefetch`, divisor fino e tradução espelhada em itálico e tom secundário.
   - Limpar abertura de chat para foco na barra e microfone quando `messages.isEmpty()`; instruir prompt de 1º turno com documento ativo para a persona calorosa de "amigo com novidades sobre a leitura".
   - Waveform da Conversa (`scaleY`), barra de leitura do Léxico (`scaleX` + `TransformOrigin(0f, 0.5f)`), `lexiShimmer` (`drawWithCache`) e espelho bilíngue sem relayout por frame; `contentType` + `ProgressiveWindowState` (pré-carregamento aos 75% do scroll) em `LexicoScreen.kt`.
   - *Critério de aceite:* Layout visual idêntico à referência aprovada com áudio inline por bloco; abertura de chat limpa e 1º turno conectado ao documento; nenhuma animação contínua altera `width`/`height` em `dp`; rolagem de listas extensas pré-carrega lote seguinte a 75%.
6. **T6 — Verificação Completa & Regressão Acumulada (`RNF-33`):**
   - Criar suíte `InstantPerformanceEngineE41Test.kt`, validar `bash scripts/check_design.sh` (`0` violações), `./gradlew :app:compileDebugKotlin` e `./gradlew :app:testDebugUnitTest` (serializado com JDK 17).
   - *Critério de aceite:* `0` violações de design, compilação limpa e 100% da suíte verde.
