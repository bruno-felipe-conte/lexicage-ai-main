# Plano de Arquitetura — Etapa 38 (`E38`): Hierarquia Visual por Objeto de Foco Único & Escala Calma

> **Fase:** `/plan` → `/build` → `/check` → `/act` (Ciclo PDCA E38 — `/auto-process`)  
> **Dependência Anterior:** `e37-fechada` (`1c76676`) · `docs/goal.md` aprovado  
> **Requisitos Cobertos:** `RF-68`, `RF-69`, `RF-70`, `RF-71`, `RF-72`, `RNF-29`, `RNF-30`  
> **ADR:** [0029-hierarquia-foco-unico-e-escala-calma.md](adr/0029-hierarquia-foco-unico-e-escala-calma.md)  
> **Status:** ✅ Concluído (`e38-fechada`)

---

## 1. Arquitetura de Tokens, Componentes & Fluxo por Aba

```mermaid
flowchart TD
    Tokens["LexiDesignTokens.kt<br/>visualChipHeight=32dp | visualSecondaryControlHeight=36dp<br/>visualPrimaryCtaHeight=42dp | touchTargetMin=48dp"]
    Comps["LexiDesignComponents.kt<br/>ActionEmphasis(PRIMARY, SECONDARY, GHOST)<br/>LexiSegmentedControl | LexiGlassBottomDock (silencioso)"]
    TopBar["LexiTopBar.kt<br/>TopBarMode: FULL (Léxico) | COMPACT (Demais) | HIDDEN (Avançado)"]
    Main["MainActivity.kt<br/>activeTab -> topBarMode + topBarContextTitle"]

    L["Léxico (Foco: palavras/revisão)<br/>TopBarMode.FULL + onboarding 1-Protagonista"]
    C["Conversa (Foco: diálogo + entrada)<br/>TopBarMode.COMPACT + 1 faixa fina silenciosa (5 tags)"]
    E["Escrita (Foco: folha/canvas)<br/>TopBarMode.COMPACT + LexiSectionHeader(compact=true)"]
    A["Ajustes (Foco: 5 blocos / Avançado)<br/>TopBarMode.COMPACT + chips escala calma"]
    P["Plugins (Foco: ferramentas)<br/>TopBarMode.COMPACT + header enxuto + filtros 32dp/48dp"]

    Tokens --> Comps
    Tokens --> TopBar
    Main --> TopBar
    Main --> L
    Main --> C
    Main --> E
    Main --> A
    Main --> P
```

---

## 2. Tabela das 5 Fronteiras

| Fronteira | Definição na Etapa 38 |
| :--- | :--- |
| **Leitura** | Leitura exclusiva dos estados existentes em `MainActivity`, `LexicoScreen`, `ConversaScreen`, `WritingLabScreen`, `PluginStoreScreen` e `AjustesScreen` — nenhuma nova consulta em disco/rede. |
| **Tempo** | Troca instantânea de `TopBarMode` por `activeTab` na main thread Compose; animações discretas (`140ms`) no indicador de aba ativa. |
| **Estado** | Tokens imutáveis (`@Immutable LexiDesignTokens`) via `LocalLexiTokens.current`; zero novas chaves em Room/SharedPreferences. |
| **Módulo** | Camada visual pura (`ui/theme`, `ui/components`, `LexiTopBar`, `MainActivity`, telas de aba). Camada de dados/LLM e invariantes de `AGENTS.md` intocados. |
| **Ciclo** | Container clicável externo $\ge 48\,\text{dp}$ garante acessibilidade e seleção nos testes Compose independentemente da altura visual interna (`32/36/42dp`). |

---

## 3. Delta STRIDE (`docs/threat-model.md`)

- **Information Disclosure:** `lexiClarityMask()` em `WritingLabScreen`, `ConversaScreen` e campos de credenciais em `AjustesScreen`/`AdvancedSettingsScreen` mantido inalterado.
- **Accessibility / Touch Target Regression (`MASVS-PLATFORM` / WCAG 2.2 AA):** separação estrita entre caixa visual interna (`32/36/42dp`) e wrapper externo clicável com `.heightIn(min = 48.dp)` + `.testTag(...)`.
- **Navigation Integrity:** atalhos para `+ Conteúdo` preservados no `TopBarMode.FULL` (Léxico) e na própria tela do `LexicoScreen`, bem como `chat_sessions_button`, `chat_doc_language_chip` e `chat_ai_status_chip` na faixa fina da `ConversaScreen`.

---

## 4. Task List (1 Commit por Fatia Lógica)

| # | Tarefa | Arquivos | Critério de Aceite |
| :---: | :--- | :--- | :--- |
| **T1** | Tokens de escala calma + `LexiActionButton(ActionEmphasis)`, `LexiSegmentedControl`, `LexiGlassBottomDock` silencioso, `LexiSectionHeader(compact)` | `LexiDesignTokens.kt`, `LexiDesignComponents.kt` | Hitbox $\ge 48\,\text{dp}$, cápsula visual calma, `check_design.sh = 0` |
| **T2** | `LexiTopBar` contextual (`TopBarMode.FULL/COMPACT/HIDDEN`) + `MainActivity` wiring | `LexiTopBar.kt`, `MainActivity.kt` | Pareto só no Léxico; altura menor nas demais abas; todos `testTag`s preservados |
| **T3** | Cabeçalho compacto de 1 faixa silenciosa na `ConversaScreen` | `ConversaScreen.kt` | 5 controles em 1 faixa $\le 56\,\text{dp}$ com hitbox $\ge 48\,\text{dp}$, sem clipping em `360dp` |
| **T4** | Foco único, 1-Protagonista e escala calma nas abas `LexicoScreen`, `WritingLabScreen`, `PluginStoreScreen`, `AjustesScreen`, `AdvancedSettingsScreen` | Arquivos das 5 abas | Máx. 1 CTA primário preenchido por dobra; cabeçalhos enxutos; `0` violações |
| **T5** | Criar `FocusHierarchyAndCalmScaleE38Test.kt` | `FocusHierarchyAndCalmScaleE38Test.kt` | Testes cobrindo `RF-68..RF-72` + `RNF-29..RNF-30` |
| **T6** | `/check` (suíte completa, APK, emulador 5 abas) + `/act` (`graphify update .`, docs PDCA, tag `e38-fechada`) | `docs/*`, `graphify-out/`, tag `e38-fechada` | `check_design.sh = 0`, `290+` verdes, screenshots das 5 abas, `e38-fechada` |
