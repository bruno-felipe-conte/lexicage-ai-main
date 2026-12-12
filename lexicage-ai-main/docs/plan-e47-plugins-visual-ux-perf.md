# Plano da Etapa 47 (`E47`) — Harmonização Visual, Micro-Interações & Motor de Performance nos 13 Workspaces de Plugins

> **Base:** `e44-fechada` (`ad612f4`, Room `v10`)  
> **ADR:** [docs/adr/0036-harmonizacao-visual-ux-performance-workspaces-plugins.md](adr/0036-harmonizacao-visual-ux-performance-workspaces-plugins.md)  
> **Requisitos cobertos:** `RF-106`, `RF-107`, `RF-108`, `RF-109`, `RF-110`, `RNF-39`

---

## 1. Slots Previstos & Arquitetura

```mermaid
flowchart LR
    Main["MainActivity"] -->|"onPrefetchAudio + onReviewLemmaOptimistic"| Bridge["LexiCoreBridge"]
    Bridge --> L1["Lote 1: FSRS / Storie / Lyric / Article"]
    Bridge --> L2["Lote 2: Dialoghi / Imitazione / Prosody / Storyteller / Socratic / Vocab"]
    Bridge --> L3["Lote 3: AnkiNotion / Obsidian / GoogleDocs"]
    Tokens["LocalLexiTokens + MaterialTheme.typography + LexiMicroInteractions + ui.perf"] --> L1
    Tokens --> L2
    Tokens --> L3
```

- **Slot preservado/retrocompatível em `LexiCoreBridge`:** `onPrefetchAudio` e `onReviewLemmaOptimistic` têm valores default seguros para testes isolados de plugins e para futuras Fases 2–3 do Drawer (`E45`/`E46`).

---

## 2. Tabela das 5 Fronteiras (`E47`)

| Operação | Leitura | Tempo | Estado | Módulo | Ciclo |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `onPrefetchAudio` no toque (`Press`) | Texto/lema atual em memória | `Dispatchers.IO` interno do `SpeechManager` | Idempotente em `TtsAudioCache` (sem side-effect em UI) | `IntentPrefetchModifier` → `LexiCoreBridge` → `SpeechManager` | Cancelável/seguro em recomposição (`rememberUpdatedState`) |
| `FSRS` fila otimista (`OptimisticQueueController`) | `lemmasFromBridge` (`StateFlow`) | Frame `0` na UI; Room em `viewModelScope` | `inFlightIds` + `dismissedIds`; rollback + `AppErrorReporter` se falhar | `FSRSFlashcardsWorkspace` → `LexiCoreBridge` → `BaseViewModel` | `reconcile(activeIds)` evita card preso; fallback ao ciclo se deck `1–2` cards esvaziar |
| `LexiInlineConfirmButton` (`storie_delete_custom_button`) | Lista de histórias customizadas | Timer interno `3000ms` (`LaunchedEffect`) | 1º toque abre confirmação `"Excluir?"`; 2º toque exclui | `StorieFilosofiaWorkspace` | Auto-reseta se usuário não confirmar |
| `LexiCopyMorphButton` (Conectores) | Payload/Markdown/URL já computados | Estado visual `1500ms` | Só escreve no `ClipboardManager` mediante clique explícito | `AnkiNotion` / `ObsidianVault` / `GoogleDocs` | Sem vazamento em logs; `https://` validado na borda |
| `horizontalEdgeFade` + `LocalLexiTokens` | `ScrollState` (`canScrollBackward`/`Forward`) | Renderização por frame GPU (`CompositingStrategy.Offscreen`) | Leitura pura de estado de scroll | 13 workspaces + `PluginStoreScreen` | Zero vazamentos; respeita `LocalReducedMotion` |

---

## 3. Lotes de Execução (1 fatia por lote)

1. **Fatia 1 (Núcleo & Ponte):** `LexiCoreBridge.kt`, `MainActivity.kt`, `ObsidianVaultExporter.kt` (`@Immutable`), `PluginStoreScreen.kt` (`tnum`).
2. **Fatia 2 (Lote 1 — Leitura, Áudio & Flashcards):** `FSRSFlashcardsWorkspace.kt`, `StorieFilosofiaWorkspace.kt`, `LyricWordSyncWorkspace.kt`, `ItalianArticleReaderWorkspace.kt`.
3. **Fatia 3 (Lote 2 — IA, Diálogo, Pronúncia & Vocabulário):** `DialoghiContextualWorkspace.kt`, `ImitazioneShadowingWorkspace.kt`, `ShadowingProsodyLabWorkspace.kt`, `GradedStorytellerWorkspace.kt`, `SocraticCageRoleplayWorkspace.kt`, `VocabolarioExplorerWorkspace.kt`.
4. **Fatia 4 (Lote 3 — Conectores & Testes):** `AnkiNotionConnectorWorkspace.kt`, `ObsidianVaultSyncWorkspace.kt`, `GoogleDocsConnectorWorkspace.kt`, `PluginsVisualUxPerfE47Test.kt`.
5. **Verificação (`/check`) & Fechamento (`/act`):** Auditoria estática (`0` botões M3 crus, `13/13` `LocalLexiTokens.current`), `scripts/check_design.sh = 0`, `:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` (`APK_SECRET_HITS=0`), emulador `Medium_Phone_API_37.0` (capturas + logcat) e tag `e47-fechada`.
