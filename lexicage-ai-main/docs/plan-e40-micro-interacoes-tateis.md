# Plano de Arquitetura — Etapa 40 (`E40`): Catálogo de Micro-Interações Táteis & Fluidez Percebida

> **Fase:** `/plan` → `/build` → `/check` → `/act` (Ciclo PDCA E40 — `/auto-process`)  
> **Dependência Anterior:** `e39-fechada` (`d40b701`)  
> **Requisitos Cobertos:** `RF-77`, `RF-78`, `RF-79`, `RF-80`, `RNF-32`  
> **ADR:** [0031-micro-interacoes-tateis-e-fluidez-percebida.md](adr/0031-micro-interacoes-tateis-e-fluidez-percebida.md)  
> **Status:** ✅ Concluído (`e40-fechada`)

---

## 1. Tabela das 5 Fronteiras (Pré-`/build`)

| Fronteira | Análise & Garantia na E40 |
| :--- | :--- |
| **1. Leitura** | Estados derivados (`firstVisibleItemIndex`, `isNearBottom`, contagem tardia de caracteres) via Compose state / `derivedStateOf` sem I/O bloqueante. |
| **2. Tempo** | Timers de micro-interação (`InlineConfirm` 3s, `CopyMorph` 1,5s, `UndoBanner` 5s, `Placeholder` 4s, `Voltar ao Topo` 3,5s) controlados por `LaunchedEffect` com cancelamento automático ao sair de composição ou interagir novamente. |
| **3. Estado** | Estados efêmeros locais de UI; nenhuma mutação de schema Room. Ações destrutivas em sessões exigem confirmação embutida (3s) antes de chamar `onDeleteConversa`. |
| **4. Módulo** | Primitivas centralizadas em `app/src/main/java/com/example/ui/components/LexiMicroInteractions.kt`; telas consomem componentes compartilhados sem duplicar lógica. |
| **5. Ciclo** | Cobertura em `MicroInteractionsE40Test.kt` + regressão completa + `scripts/check_design.sh` = `0` + validação visual no emulador + tag `e40-fechada`. |

---

## 2. Tarefas Atômicas
- **Passo 3:** Criar `LexiMicroInteractions.kt` + evoluir `LexiActionButton`, `LexiGlassBottomDock` e `LexiSegmentedControl` em `LexiDesignComponents.kt`.
- **Passo 4:** Aplicar morphing Microfone ↔ Enviar, barra elástica, Waveform inline, placeholder vivo, contador tardio, borda suave, pílula magnética `↓`, cópia rápida, pensamento orgânico, `animateItem()`, `horizontalEdgeFade` e `LexiInlineConfirmButton` em `ConversaScreen.kt`.
- **Passo 5:** Aplicar barra de leitura `2.dp` + Voltar ao Topo tardio + `animateItem()` em `LexicoScreen.kt`; focus dimming + contador tardio em `WritingLabScreen.kt`; `horizontalEdgeFade` + `animateItem()` em `PluginStoreScreen.kt`.
- **Passo 6:** Criar `MicroInteractionsE40Test.kt` e rodar `scripts/check_design.sh` + `./gradlew :app:testDebugUnitTest :app:assembleDebug`.
- **Passo 7:** Validar morphing e dock deslizante no emulador `Medium_Phone_API_37.0`, auditar segredos, fechar docs PDCA e criar tag **`e40-fechada`**.
