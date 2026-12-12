# Plano de Execução da Etapa 60 (`E60`): Balão-Gota de Palavra, Pronúncia para Brasileiros & Áudio Isolado

> **Fase:** `/plan` → `/build` → `/check` → `/act` (Modo `/auto-process`)  
> **Base:** `e59-fechada` (`603f4ba`, Room `v16`) · **Nova Versão Room:** `v17` (`17.json`)  
> **ADR:** [`docs/adr/0051-balao-gota-palavra-pronuncia-ptbr-audio-isolado-room-v17.md`](adr/0051-balao-gota-palavra-pronuncia-ptbr-audio-isolado-room-v17.md)  
> **Contrato:** [`docs/contratos/word-card-ptbr-v2.md`](contratos/word-card-ptbr-v2.md)  
> **Requisitos:** `RF-205`, `RF-206`, `RF-207`, `RF-208`, `RF-209`, `RF-210`, `RNF-65`, `RNF-66`

---

## 1. Referências Técnicas & Compatibilidade de Stack
- **AndroidX Room `2.x` (`MIGRATION_16_17`):** `ALTER TABLE ... ADD COLUMN ... TEXT NOT NULL DEFAULT ''` suportado nativamente pelo SQLite embarcado do Android, mantendo linhas antigas válidas e exportando `schemas/.../17.json` via KSP Room schema compiler.
- **Jetpack Compose (`GenericShape`, `LinkAnnotation.Clickable`, `TextLayoutResult.getBoundingBox`, `WindowInsets.ime`):** já presentes e ativos no projeto (mesma versão configurada em `gradle/libs.versions.toml`), garantindo cálculo exato de âncora em `rootCoords` sem dependências externas novas.

---

## 2. Arquitetura & Fluxo de Dados

```mermaid
flowchart LR
    CHAT["ConversaScreen\n(Bolha IA / Correção IA)"] -->|tap + anchorOffset + sentenceCtx| OVERLAY["ChatActiveOverlay.WORD_DROP\n(WordDropPopover Liquid Glass)"]
    CHAT -->|auto-play 1.0x| TTS["SpeechManager.speakIsolatedWord\n(1.0x / 0.65x sem mutar global)"]
    TTS --> ROUTER["HybridTtsRouter\n(speedOverride por TtsRequest)"]

    OVERLAY -->|openWordDrop| VM["BaseViewModel"]
    VM -->|getOrEnrich allowCloud| SVC["WordCardEnrichmentService"]
    SVC -->|0ms hit| ROOM["LexiCageDatabase v17\n(word_card_cache)"]
    SVC -->|offline / NATIVE 1B| PHON["PtBrPhoneticFallback\n(determinístico por ISO)"]
    SVC -->|1ª consulta / bg refresh| LLM["LLMManager.enrichWordCardJson\n(sentenceContext + PT-BR)"]

    OVERLAY -->|Ver completo| FULL["EnrichedWordCardModal\n(PT-BR + IPA + 🔊/🐢 + SRS)"]
    LEX_TETRIS["Léxico & Tetris"] -->|openEnrichedWordCard| VM
```

- **Dependência unidirecional (`módulo → núcleo`):** `WordDropPopover` (`ui/components`) e `EnrichedWordCardModal` (`ui/lexico`) são componentes de apresentação puros orientados por estado `@Immutable`; `PtBrPhoneticFallback` reside em `core/language` sem dependência de UI/IA; toda orquestração passa por `BaseViewModel`.
- **Slots previstos:**
  - `WordCardCacheEntity v17` expõe `pronunciationPtBr` e `articulationTipPtBr` prontos para o backup completo da **`E62`** (`RF-203`);
  - `WordDropPopover` + `computeWordDropPlacement` nascem desacoplados para eventual reutilização em telas de leitura pós-`E62`;
  - `SpeechManager.speakIsolatedWord(word, rate)` define fronteira estável de reprodução pontual por velocidade.

---

## 3. Tabela das 5 Fronteiras

| Fronteira | Definição na `E60` |
| :--- | :--- |
| **Leitura** | `WordCardEnrichmentService.getOrEnrich` lê `word_card_cache` por `cacheKey` em `Dispatchers.IO`; `BaseViewModel` consulta `lemas` e `savedLemmaWords` já em memória (`StateFlow`) para hints/status SRS sem consulta redundante na UI Thread. |
| **Tempo** | Toque dispara som isolado + abre o balão-gota no mesmo frame; cache hit e fallback `PtBrPhoneticFallback` resolvem localmente (`0ms` de rede); chamadas nuvem e re-enriquecimento silencioso de cards legados rodam assincronamente em `viewModelScope`/`Dispatchers.IO`. |
| **Estado** | `@Immutable` em `PtBrPronunciationEstimate`, `WordDropPlacement`, `WordDropRequest`, `EnrichedWordCard`, `EnrichedWordCardUiState` e `ChatActiveOverlay.WORD_DROP`. Estado de UI exclusivo no chat garante apenas `1` overlay ativo por vez. |
| **Módulo** | Novos arquivos dedicados: `core/language/PtBrPhoneticFallback.kt` e `ui/components/WordDropPopover.kt`. Evoluções retrocompatíveis (com defaults opcionais) em `WordCardCacheEntity`, `LexiCageDatabase`, `LLMManager`, `WordCardEnrichmentService`, `HybridTtsRouter`, `SpeechManager`, `BaseViewModel`, `MainActivity`, `ConversaScreen` e `EnrichedWordCardModal`. |
| **Ciclo** | Coroutines de busca/refresh ligadas a `viewModelScope` verificam se `_activeWordDropRequest.value?.word` ainda corresponde à palavra aberta antes de publicar resultado; `WORD_DROP` fecha ao abrir teclado (`WindowInsets.ime`), rolar lista (`listState.isScrollInProgress`) ou tocar fora; `wipeAllUserData()` continua limpando `word_card_cache`. |

---

## 4. Decomposição em Fatias Atômicas & Matriz de Aceite

| Fatia | Escopo | Requisitos | Critério / Teste Verificável |
| :---: | :--- | :--- | :--- |
| **F1** | `PtBrPhoneticFallback.kt`, `WordCardCacheEntity.kt`, `LexiCageDatabase.kt` (`MIGRATION_16_17`), `LLMManager.kt` (`sentenceContext` + PT-BR), `WordCardEnrichmentService.kt` | `RF-206`, `RF-208`, `RF-209`, `RNF-66` | Unitários `PtBrPhoneticFallback` + `WordCardEnrichmentService` + `DocumentArchitectureAndMigrationI02Test` (`MIGRATION_16_17` + `17.json`) + `NoHardcodedLanguageLiteralTest` |
| **F2** | `HybridTtsRouter.kt` (`speedOverride`) + `SpeechManager.kt` (`speakIsolatedWord`, `1.0f`/`0.65f` sem mutar global) | `RF-207`, `RNF-66` | Teste unitário verificando `TtsRequest.speed` isolado (`1.0f`/`0.65f`) mantendo `_speechRate` / `TtsSettings.speed` inalterado |
| **F3** | `BaseViewModel.kt` (`openWordDrop`, `dismissWordDrop`, `refreshWordDropWithAi`, `promoteWordDropToFullCard`, bg refresh) + `MainActivity.kt` | `RF-205`, `RF-208`, `RF-209`, `RF-210` | `:app:compileDebugKotlin` + integração nos testes Compose/ViewModel |
| **F4** | `WordDropPopover.kt` (`DropBubbleShape`, `computeWordDropPlacement`), `ConversaScreen.kt` (`WORD_DROP`, clique IA + correção), `EnrichedWordCardModal.kt` | `RF-205`, `RF-206`, `RF-207`, `RF-210`, `RNF-65` | Dual verification geométrica (`computeWordDropPlacement`), Robolectric UI `>= 48.dp`, `scripts/check_design.sh = 0` |
| **F5** | `E60WordDropBubbleAndPtBrPronunciationTest.kt`, `DocumentArchitectureAndMigrationI02Test.kt`, `docs/MAPA.md`/`mapa.json`, `/check` completo e `/act` | `RF-205..RF-210`, `RNF-65..RNF-66` | `:app:testDebugUnitTest :app:assembleDebug` verdes, `verificar-mapa.js` OK, tag `e60-fechada` |

---

## 5. Nota Operacional da Working Tree
- Existem 26 arquivos pré-existentes modificados fora desta etapa (Ajustes/Drawer/Lembretes + `ADR 0050`). A `E60` **não reverte nem altera** esses arquivos de terceiros fora dos pontos necessários de integração, e fará `git add` seletivo apenas nos arquivos da `E60` ao fechar a tag `e60-fechada`.
