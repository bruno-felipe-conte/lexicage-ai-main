# ADR 0036 — Harmonização Visual, Micro-Interações Táteis e Motor de Performance nos 13 Workspaces de Plugins

- **Data:** 29/11/2026
- **Status:** Aprovado (`/auto-process`, Etapa `E47`)
- **Contexto:** [docs/design-system.md](../design-system.md), [ADR 0007](0007-unificacao-design-system-visual-editorial.md), [ADR 0029](0029-hierarquia-visual-foco-unico-e-escala-calma.md), [ADR 0031](0031-catalogo-micro-interacoes-tateis-e-fluidez.md), [ADR 0032](0032-motor-performance-instantanea-e-fidelidade-tatil.md), [ADR 0034](0034-padroes-mestres-ai-ux-resiliencia-acessibilidade.md)

## Contexto

Enquanto o aplicativo principal (`ConversaScreen`, `LexicoScreen`, `WritingLabScreen`, `AjustesScreen` e `PluginStoreScreen`) consolidou o Design System *Atelier Editorial Ancorado* (hierarquia 1-Protagonista com `ActionEmphasis`, escala calma `visual*Height`, `MaterialTheme.typography.*` com números tabulares `tnum`, micro-interações táteis `LexiMicroInteractions.kt`, motor de performance `com.example.ui.perf` e `@Immutable`), uma auditoria estática nos 13 workspaces individuais de `app/src/main/java/com/example/ui/screens/plugins/*.kt` revelou assimetria:

- `42` botões Material 3 crus (`Button`, `OutlinedButton`, `TextButton`) sem `LexiActionButton` nem `ActionEmphasis` (`1` protagonista preenchido por tela/modal).
- `3` workspaces sem consumo de `LocalLexiTokens.current` (`DialoghiContextualWorkspace`, `ImitazioneShadowingWorkspace`, `SocraticCageRoleplayWorkspace`) e alto volume de `.sp` soltos em cabeçalhos, badges e subtítulos.
- Zero uso de `horizontalEdgeFade` em faixas horizontais roláveis, `LexiCopyMorphButton` nos conectores, `LexiInlineConfirmButton` na exclusão customizada do `StorieFilosofiaWorkspace`, ou `LexiBreathingStatusRow` nos feedbacks de geração/sync.
- Zero uso de `Modifier.intentPrefetch` nos botões de áudio/🔊 dos 9 workspaces com TTS e ausência de `OptimisticQueueController` na fila do `FSRSFlashcardsWorkspace`.
- `ObsidianSyncResult` e structs locais em `StorieFilosofiaWorkspace` sem `@Immutable`.

## Opções Consideradas

1. **Migração parcial por amostragem (apenas 2–3 plugins):** manteria a inconsistência visual no catálogo de plugins.
2. **Harmonização integral dos 13 workspaces em 3 lotes auditáveis + ponte retrocompatível `LexiCoreBridge`:** padroniza botões, escala calma, tipografia + `tnum`, micro-interações e `com.example.ui.perf` em uma única etapa com preservação estrita de `testTag`s, `0` alterações de lógica de negócio, `0` migrations Room e `0` novas dependências.

## Decisão

Adotar a **Opção 2** na Etapa `E47` (`RF-106`..`RF-110`, `RNF-39`):

1. **Ponte retrocompatível (`LexiCoreBridge` + `MainActivity`):**
   - Adicionar `onPrefetchAudio: (String) -> Unit = {}` e `onReviewLemmaOptimistic` com default retrocompatível chamando `onReviewLemmaWithFsrs`.
   - Em `MainActivity`, conectar `speechManager.prefetchAudio(it)` e `viewModel.reviewLemmaWithFsrsOptimistic(...)`.
2. **Hierarquia 1-Protagonista & Botões Editoriais (`LexiActionButton`):**
   - Eliminar 100% dos `Button`/`OutlinedButton`/`TextButton` crus nos 13 workspaces (`0` ocorrências), usando `ActionEmphasis.PRIMARY` apenas na ação protagonista de cada seção/modal e `SECONDARY`/`GHOST` nas ações de apoio.
   - Rótulos de `LexiActionButton` mantidos em linha única (`maxLines = 1`), com hitbox externo `>= 48.dp` e `tokens.visualChipHeight` / `tokens.visualSecondaryControlHeight` nos chips e seletores.
3. **Tipografia Editorial & Métricas Tabulares (`tnum`):**
   - Migrar cabeçalhos, subtítulos, labels e badges para `MaterialTheme.typography.*` (`LexiFonts.Reading`/`Ui`/`Mono`) e aplicar `fontFeatureSettings = "tnum"` em timers, XP, contadores e scores (inclusive contadores de plugins ativos em `PluginStoreScreen.kt`), preservando tamanhos de leitura confortável em textos literários/flashcards.
4. **Micro-Interações Táteis & Movimento Reduzido (`LocalReducedMotion`):**
   - Aplicar `Modifier.horizontalEdgeFade` ANTES de `.horizontalScroll(...)` em todas as barras horizontais roláveis.
   - Aplicar `LexiCopyMorphButton` nos previews/links copiáveis dos 3 conectores (sem remover `button_copy_connector_payload` nem `gdocs_copy_link_button`).
   - Aplicar `LexiInlineConfirmButton` na exclusão customizada em `StorieFilosofiaWorkspace` mantendo `testTag("storie_delete_custom_button")`.
   - Exibir `LexiBreathingStatusRow` durante estados ativos de geração IA / sincronização.
5. **Performance Instantânea & `@Immutable`:**
   - Adicionar `Modifier.intentPrefetch` nos botões de áudio/🔊 dos 9 workspaces com TTS.
   - Integrar `rememberOptimisticQueueController()` em `FSRSFlashcardsWorkspace` com fallback seguro para decks pequenos (`1–2` cards) e rollback + `AppErrorReporter` em erro.
   - Anotar `ObsidianSyncResult` e data classes/enums locais de `StorieFilosofiaWorkspace` com `@Immutable`.

## Consequências

- **Positivas:** Paridade visual, tátil e de fluidez de 60/120 fps entre o aplicativo principal e todos os 13 workspaces de plugins; zero novas migrations Room (`v10` intacto); 100% de retrocompatibilidade para testes existentes.
- **Negativas / Trade-offs:** Rótulos dos 4 botões FSRS adaptados para formato compacto de 1 linha (`1·Repetir`, `2·Difícil`, `3·Bom`, `4·Fácil`) dentro de `LexiActionButton`; testes que acionavam remoção instantânea em `storie_delete_custom_button` passam a acionar 2 toques (`LexiInlineConfirmButton`).

## Plano de Reversão

- Nenhuma alteração de schema Room ou dependência Gradle. Reverter os commits da `E47` restaura integralmente a tag `e44-fechada` sem risco de perda de dados.
