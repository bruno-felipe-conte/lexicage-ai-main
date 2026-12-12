# 03 — Interface, Telas e Experiência do Usuário

> **Referências cruzadas:** [02_INVENTARIO_DE_FUNCIONALIDADES.md](02_INVENTARIO_DE_FUNCIONALIDADES.md) · [06_ARQUITETURA_TECNICA.md](06_ARQUITETURA_TECNICA.md) · [09_DIAGRAMAS_E_FLUXOS.md](09_DIAGRAMAS_E_FLUXOS.md)

---

## 1. Estrutura de Navegação e Arquitetura de Shell (`MainActivity.kt`)
O aplicativo utiliza **Activity única** (`com.example.MainActivity`) com `enableEdgeToEdge()`, sem Navigation Graph baseado em strings externas — o roteamento principal é controlado reativamente por estado inteiro `activeTab` (`0..4`) em `BaseViewModel` e renderizado com `AnimatedContent` (`slideInHorizontally` + `fadeIn` / `slideOutHorizontally` + `fadeOut`) dentro de um `Scaffold` (`MainActivity.kt:280-585`).

- **Overlay Contínuo Liquid Glass (Etapa 5):**
  - `LexiTopBar` flutua no topo (`zIndex(10f)`, `alpha = 0.76f`) exibindo título, progresso Pareto, idioma, ações rápidas de upload/texto e chips dos **plugins fixados** (`isPinnedToTopBar`).
  - `LexiGlassBottomDock` flutua no rodapé (`28.dp` de raio, cápsula translúcida) com 5 abas:
    - `0`: **Léxico** (`LexicoScreen`)
    - `1`: **Conversa** (`ConversaScreen`)
    - `2`: **Escrita** (`WritingLabScreen`)
    - `3`: **Ajustes** (`AjustesScreen`)
    - `4`: **Plugins** (`PluginStoreScreen`)
  - As listas de conteúdo recebem `contentPadding` superior e inferior calibrados (`pluginStoreTopPadding` medido dinamicamente via `onSizeChanged` em `MainActivity.kt:242-248`), permitindo que cards deslizem *por trás* das barras translúcidas sem corte seco.

---

## 2. Catálogo de Telas, Modais e Fluxos de Interação

### 2.1 Aba 0 — [`LexicoScreen.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/ui/LexicoScreen.kt)
- **O que o usuário vê:** Gráfico evolutivo (`LexicalCageEvolutionChart`), barra de busca com debounce (300ms), 5 filtros (`Diário 3+2`, `Essenciais`, `Nicho`, `Todos`, `Dominadas`) e lista de cards expansíveis de lemas (`LexiSurfaceCard`).
- **Ações:** Buscar, filtrar, expandir variações morfológicas, ouvir pronúncia TTS, confirmar revisão (`confirmReviewSuccess`/`Forgot`), marcar como dominada/restaurar, importar arquivo (`onPickFile`), colar texto (`ImportTextDialog`) ou carregar amostra (*Il Gattopardo*).
- **Estados vazios:** `LexiEmptyState` com botões de importação imediata quando nenhum lema está carregado.

### 2.2 Aba 1 — [`ConversaScreen.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/ui/ConversaScreen.kt)
- **O que o usuário vê:** Seletor/gerenciador de conversas, pílulas dos documentos associados, banner de conselho gramatical (`lastGrammarAdvice`) / painel de erros recorrentes, bolhas conversacionais adaptativas (`LiquidAdaptiveBubble`) com palavras bônus clicáveis e barra inferior `LexiGlassInputBar` + controles de voz/velocidade (`0.5x..2.0x`) e Hands-Free.
- **Carregamento:** `ConversaShimmerResultCard` e exibição em tempo real do texto de *streaming* (`streamingReply`) já sanitizado pelo `TutorTurnParser.extractStreamingReply`.
- **Modais:** Diálogo de criação de nova conversa com vínculo de documentos e diálogo de explicação de erro/palavra bônus.

### 2.3 Aba 2 — [`WritingLabScreen.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/ui/screens/WritingLabScreen.kt) + [`DrawingCanvas.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/ui/screens/DrawingCanvas.kt)
- **O que o usuário vê:** Modos de foco (`CANVAS_FOCUSED`, `TEXT_FOCUSED`, `SPLIT_VIEW`), papel pautado opcional, barra de ferramentas (caneta, borracha por traço, toggle **Modo Caneta Exclusiva**, desfazer, refazer, limpar, transcrever OCR), campo de rascunho editável, microfone para ditado, cobertura Pareto ao vivo e resultado da análise gramatical/estilística.
- **Comportamento específico de dispositivo (Tablets/Stylus):** Quando `isStylusOnlyMode = true`, toques de 1 dedo/palma (`MotionEvent.TOOL_TYPE_FINGER`) dentro do canvas são 100% descartados para desenho, enquanto botões da toolbar e zoom/scroll de 2 dedos continuam ativos.
- **Erros e feedback:** Mensagem clara em `ocrErrorNotice` preservando os traços intactos na tela em caso de falha de transcrição.

### 2.4 Aba 3 — [`AjustesScreen.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/ui/AjustesScreen.kt)
- **O que o usuário vê:** `LexiSegmentedControl` rolável com 5 sub-abas:
  1. **🌐 Idiomas Globais:** `TopLanguagesSelectorCard`, idioma da UI (`PT`/`IT`) e `VoiceLemmaDictationCard`.
  2. **🤖 IA & Modelos:** `LexiSegmentedControl` (*Nuvem* vs. *Offline*), seleção de provedor (Gemini, Custom API com 11 `LexiPresetChip`s para Groq/OpenAI/OpenRouter, Ollama) e `NativeLlmCatalogCard` (download/importação `.litertlm` + token HF).
  3. **🎨 Aparência:** Grade com os **6 temas dinâmicos** em `LexiSurfaceCard(translucent = true)`.
  4. **⚡ Conexões:** URL do servidor local `server.py` + teste `/api/health`.
  5. **📊 Dados & Retenção:** `LexicalParetoRechartsDashboard`, métricas do cache Room (`LemmaCacheManager`), limpeza de cache e modal `Dialog` 24dp para reset de banco.

### 2.5 Aba 4 — [`PluginStoreScreen.kt`](file:///mnt/c/Users/bruno/Downloads/lexicage-ai%20%281%29/app/src/main/java/com/example/ui/screens/PluginStoreScreen.kt) + `ActivePluginWorkspaceModal`
- **O que o usuário vê:** Abas `Catálogo` vs. `Instalados` (`plugin_tab_catalog`, `plugin_tab_installed`), campo de busca (`plugin_search_input`), 6 chips de filtro de categoria (`PluginStoreFilter`, altura $\ge 48\,\text{dp}$) e cards translúcidos para os 12 plugins com badges `LexiPillBadge` e botões Instalar / Fixar no Topo / Abrir / Desinstalar.
- **Modal de Workspace:** `ActivePluginWorkspaceModal` abre o workspace selecionado dentro de `LexiGlassModalContainer` (`24.dp` de raio, menisco superior, banner `LexiPluginEventBus` ao vivo e `BackHandler`).

---

## 3. Design System Liquid Glass & Acessibilidade (`docs/design-system.md`)
- **Tokens canônicos (`LexiDesignTokens.kt`):** Raios (`18.dp` card, `24.dp` modal, `28.dp` dock), alvo mínimo tátil (`touchTargetMin = 48.dp`), `surfaceTranslucent`, `surfaceModalTranslucent`, `meniscusHighlight` e borda volumétrica `lexiVolumetricGlassBorder`.
- **Componentes reutilizáveis (`LexiDesignComponents.kt`):** `LexiSurfaceCard`, `LexiGlassBottomDock`, `LexiGlassInputBar`, `LexiSegmentedControl`, `LexiActionButton`, `LexiPresetChip`, `LexiPillBadge`, `LexiSectionHeader`, `LexiEmptyState`, `LexiGlassModalContainer` e `LiquidAdaptiveBubble` (auto-expansão vertical + scaling tipográfico > 250 caracteres).
- **6 Temas Dinâmicos (`ThemeConfig.kt` / `Theme.kt`):**
  - *Claros:* Cupertino Pure, Pergaminho & Âmbar Editorial, Sálvia Nórdico Minimal.
  - *Escuros:* Espresso Dark Edition, Midnight Obsidian, Floresta Nórdica.
  - Correção `isThemeDark = themeConfig.isDark || darkTheme` + contraste dinâmico de `contentColor` validados em `ThemeContrastAccessibilityTest.kt` e `AccessibilityAndThemesE2ETest.kt`.
- **Micro-interações (`LexiMotionModifiers.kt`):** `bouncingClickable`, `bounceClick` e `gentlePulse`.
- **Responsividade:** Validada programaticamente inclusive em viewport estreita de `360dp` (`NarrowViewport360dpAccessibilityTest`) e ausência total de sliders/bancadas de laboratório (`AGENTS.md`).
