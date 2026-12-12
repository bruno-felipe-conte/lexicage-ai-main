# ADR 0032 — Motor de Performance Instantânea (Real + Percebida)

- **Status:** Implementado (`e41-fechada`)
- **Data:** 28/11/2026
- **Requisitos:** `RF-81`, `RF-82`, `RF-83`, `RF-84`, `RF-85`, `RF-86`, `RNF-33`

## Contexto
Ao avaliar o catálogo de 17 técnicas de aceleração (Performance Percebida, Dados/Arquitetura e Renderização 60–120 FPS) contra o código real do LexiCage AI (Kotlin `2.2.10`, Jetpack Compose BOM `2024.09.00`, Room `2.7.0`, Coroutines `1.10.2`), constatamos que o app já possui streaming em 2 fases, arquitetura local-first, FTS4 e queries de atualização parcial (`LemaDao.updateFsrsReview`), enquanto os maiores gargalos reais de latência e jank estão em:
1. Coleta de 37 `StateFlow`s na raiz `LexiCageApp` (`MainActivity.kt`) e `textInput` na raiz de `ConversaScreen.kt` (recomposições em cascata).
2. Cálculo síncrono de Pareto na Main Thread em `WritingLabViewModel.updateDraftText`.
3. Cache apenas em disco (`TtsAudioCache`, `LemmaCacheManager`), lookup/preparo de `MediaPlayer` e escrita JSONL síncrona de `AppMetricsTracker` na UI thread.
4. `reviewLemmaWithFsrs` usando `getLemaComVariacoesById` (JOIN desnecessário de variações).
5. Falta de Optimistic UI em `QuickReviewBanner` e envio de chat, falta de prefetch tátil (`PointerEventType.Press`), animações de Waveform/barra de leitura/shimmer fora de `graphicsLayer`/`drawWithCache`, falta de janela progressiva (75% scroll) + `contentType` no Léxico e ausência de cache SWR para modelos Gemini.

## Opções Consideradas
- **Opção A (Escolhida):** Plano completo focado nos gargalos reais auditados — Estado Granular + Cache L1/L2 + Debounce 200ms na Escrita + Optimistic UI (FSRS + Chat) + Prefetch Tátil (`PointerEventType.Press`) + GPU-Only (`graphicsLayer`/`drawWithCache`) + Scroll Progressivo 75% + Query Leve (`getLemaById`) + SWR de modelos Gemini.
- **Opção B:** Escopo mínimo restrito apenas à camada de UI (Estado Granular, Optimistic UI, Prefetch e GPU-Only), postergando L1/L2 e SWR.
- **Opção C:** Seguir o rascunho prévio literal sem auditoria de código (descartada por referenciar arquivos/métodos inexistentes como `LemmaListContent.kt` e duplicar `updateFsrsReview`).

## Decisões

1. **Módulo Isolado `com.example.ui.perf` (`RF-81`, `RF-82`, `RF-84`):**
   - Criar fachada pública única expondo `Modifier.intentPrefetch` (`PointerEventType.Press` em `PointerEventPass.Initial` sem consumir o gesto), `OptimisticQueueController` (avanço no frame 0, bloqueio de duplo clique e rollback em falha de I/O) e `ProgressiveWindowState` (expansão antecipada aos 75% do scroll).
2. **Optimistic UI no Ciclo FSRS e no Chat (`RF-81`):**
   - `QuickReviewBanner` avança o card imediatamente no frame 0 enquanto `reviewLemmaWithFsrs` executa em `Dispatchers.IO`, revertendo caso ocorra erro de I/O.
   - `BaseViewModel.sendMessage` insere bolha otimista do usuário na UI antes da gravação Room e reconcilia por UUID único sem duplicar itens.
3. **Prefetch Tátil & Cache L1 RAM → L2 Disco (`RF-82`):**
   - `SpeechManager.prefetchAudio(text)` (com throttle `1500ms`) pré-aquece tanto o `TtsAudioCache` L1 quanto o `HybridTtsRouter.prefetchSentence()` (`ADR 0033`) no toque inicial (`Press`, ~80–130ms antes do `Release`) nos botões 🔊 da Conversa, Léxico, Palácio e `QuickReviewBanner`.
   - `TtsAudioCache` (L1 RAM `LinkedHashMap` LRU puro de 4 MB → L2 disco 20 MB) e `LemmaCacheManager` (L1 RAM `LinkedHashMap` LRU de 64 entradas → L2 Room) evitam I/O síncrono na Main Thread e rodam sem erros de mock em testes JVM puros; preparo de `MediaPlayer` e persistência de `AppMetricsTracker` executam em `Dispatchers.IO`.
4. **Estado Granular, Query Leve & Debounce na Escrita (`RF-83`):**
   - `ChatInputBar` isolado em `ConversaScreen.kt`; coleta de `WritingLabViewModel` (`WritingLabTabHost`) e `streamingReply` (`ConversaTabHost`) isolada fora da raiz `LexiCageApp` em `MainActivity.kt`.
   - `WritingLabViewModel.updateDraftText` aplica debounce de `200ms` em `Dispatchers.Default` para `ParetoCalculator` mantendo `_draftText` imediato.
   - `LemaDao.getLemaById(id: String): Lema?` elimina o JOIN de variações dentro de `VocabularyRepository.reviewLemmaWithFsrs`, `markMastered` e `saveBonusWordToSrs` (mantendo o `updateFsrsReview` parcial já existente).
5. **Animações GPU-Only, Scroll 75%, SWR & Espelho Bilíngue com Áudio Inline (`RF-84`, `RF-85`, `RF-86`):**
   - Waveform (`scaleY`), barra de leitura do Léxico (`scaleX` + `TransformOrigin(0f, 0.5f)`), `lexiShimmer` (`drawWithCache` + `onDrawBehind`) e espelho bilíngue executam em composição/desenho GPU sem relayout por frame.
   - `LexicoScreen` adota `contentType` + `ProgressiveWindowState` (pre-fetch a 75% da lista).
   - `BaseViewModel` persiste o catálogo de modelos Gemini com TTL de 6h (Stale-While-Revalidate) em `lexicage_swr_prefs` (zero chaves) e `AiMessageTextContent` exibe botão 🔊 inline (`>= 48.dp`) com `intentPrefetch` por bloco sob `RF-85` (suprimido sob Foco Auditivo).

## Consequências
- Ganho simultâneo de velocidade real (menos recomposições, menos trabalho na Main Thread, L1 RAM e query sem JOIN) e velocidade percebida (frame 0 e prefetch no `Press`).
- `0` migrations no schema Room v9 e `0` novas dependências no Gradle.
- Requer atenção estrita à preservação de todos os `testTag`s, `Modifier.lexiClarityMask()`, alvos $\ge 48\,\text{dp}$ e modelos `@Immutable` (`RNF-33`).
