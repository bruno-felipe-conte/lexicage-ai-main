# ADR 0035 — Navegação por Drawer Estilo Gemini e Histórico Persistente de Conversas

- **Data:** 2026-11-29
- **Status:** Aprovado (`/auto-process`, Fase 1 / `E44`)
- **Contexto:** [docs/specs/drawer-estilo-gemini.md](../specs/drawer-estilo-gemini.md), [docs/design-system.md](../design-system.md)

## Contexto

Até a `E43`, a troca entre sessões de conversa ocorria dentro de um modal (`chat_sessions_modal`) acionado por um botão de pasta no cabeçalho compacto da aba Conversa (`ConversaScreen.kt`), enquanto as 5 abas principais viviam exclusivamente no `LexiGlassBottomDock`. Essa estrutura dificultava a alternância rápida entre chats em celulares e subutilizava a largura útil em tablets/paisagem (`>= 840dp`), além de não oferecer busca, fixação (`pin`), renomeação na UI, filtragem nem geração automática de títulos.

Adicionalmente, três testes unitários isolados de `ConversaScreen` (`FocusHierarchyAndCalmScaleE38Test`, `ProgressiveChatAndPalaceE2ETest` e `UxReorganizationI06Test`) dependiam diretamente de `chat_sessions_button` / `chat_sessions_modal` dentro de `ConversaScreen`, e quatro testes de `MainActivity` verificavam `tab_button_*` no `LexiGlassBottomDock`.

## Opções Consideradas

1. **Migração em big-bang (Drawer + Plugins + Seletor de Provedor + Remoção do Dock de uma só vez):** alto risco de regressão em `MainActivity`, `ConversaScreen` e testes E2E.
2. **Migração incremental em 3 fases (`E44` Drawer + Histórico → `E45` Plugins no Drawer → `E46` TopBar + `ChatInputBar` + `NAV_STYLE`):** entrega valor imediato na Fase 1, mantém `LexiGlassBottomDock` funcional nas Fases 1–2 (usando `useCanonicalTabTags = false` no drawer para evitar duplicidade de `testTag`) e realiza o cutover limpo na Fase 3.

## Decisão

Adotar a **Opção 2** em 3 etapas (`E44`, `E45`, `E46`), com as seguintes invariantes arquiteturais para a **Fase 1 (`E44`)**:

1. **Drawer responsivo com breakpoint em `PERMANENT_DRAWER_MIN_WIDTH_DP = 840.dp`:**
   - `< 840.dp`: `ModalNavigationDrawer` com gestos habilitados exceto na aba Escrita (`activeTab == 2`, para proteger o canvas de desenho) ou em foco total (`hideAppChrome`).
   - `>= 840.dp`: painel permanente lateral de `280.dp` (`DRAWER_PANEL_WIDTH_DP`), colapsável e com estado persistido em `UiPreferencesRepository` (`drawer_collapsed`). O `widthIn(max = 840.dp)` passa a limitar apenas a área de conteúdo principal.
2. **Migration Room aditiva `9 → 10`:**
   - Adicionar `isPinned: Boolean = false`, `titleSource: String = "DEFAULT"` (`DEFAULT | AUTO | USER`) e índice composto `(isPinned, atualizadaEm)` em `conversas`.
   - `renameConversa` e `setPinned` **não** alteram `atualizadaEm`, preservando a ordem cronológica real das mensagens.
   - `updateAutoTitleIfDefault` atualiza apenas linhas com `titleSource = 'DEFAULT'`, garantindo que títulos editados pelo usuário (`USER`) nunca sejam sobrescritos.
3. **Título automático assíncrono não-bloqueante:**
   - Executado em `scope.launch` após a 1ª resposta da IA em conversa livre (`FREE` / `FREE_CHAT`) com `titleSource == DEFAULT`.
   - Para `LLMProvider.NATIVE`, utiliza heurística local determinística (`LLMManager.buildLocalHeuristicTitle`, até 5 palavras da mensagem do aluno) sem chamada de modelo.
   - Para provedores em nuvem/Ollama, reutiliza `LLMManager.generateFreeformPrompt` via `generateConversationTitle` com `maxTokens = 2048` (respeitando a invariante de modelos *thinking* do `AGENTS.md`).
4. **Contrato de `testTag`s, `NAV_STYLE` e regressão acumulada:**
   - `chat_sessions_button` e `chat_new_free_session_btn` migram de `ConversaScreen` (`chat_sessions_modal`) para `LexiTopBar` (hambúrguer) e `LexiNavigationDrawer` ("Nova conversa").
   - Os 3 testes isolados de `ConversaScreen` (`FocusHierarchyAndCalmScaleE38Test`, `ProgressiveChatAndPalaceE2ETest`, `UxReorganizationI06Test`) são atualizados para refletir a remoção de `chat_sessions_modal`, mantendo a cobertura equivalente em `DrawerUiE44Test`.
   - Adenda pós-`/check` (`PENDENTE-E44-04 = Opção A ⭐`): antecipado `NavStyle` (`DOCK | DRAWER`, padrão `DRAWER` em `UiPreferencesRepository`) para ocultar `LexiGlassBottomDock` quando `NAV_STYLE == DRAWER` (eliminando duplicidade visual com a barra lateral sem apagar o composable), ativar `useCanonicalTabTags = true` (`tab_button_*` no drawer) e incluir o item `Plugins` (`tab_button_plugins`) no slot reservado do drawer até a Fase 2; testes `MainActivity*` atualizados para abrir o drawer antes de clicar em `tab_button_*`.

## Consequências

- **Positivas:** Alternância rápida entre conversas, busca com escape SQL seguro (`ESCAPE '\'`), filtros por fixadas/documento/idioma, suporte nativo a telas largas/tablet e zero quebra do Design System *Atelier Editorial Ancorado* (6 temas, `LocalLexiTokens`, `LexiFonts`).
- **Negativas / Trade-offs:** Incremento da versão do schema Room (`9 → 10`) exigindo plano de reversão via backup JSON/exportação prévia caso haja downgrade manual de APK; remoção definitiva do antigo modal de sessões dentro de `ConversaScreen`.

## Plano de Reversão

- A migration `9 → 10` é exclusivamente aditiva (`ALTER TABLE ... ADD COLUMN ... DEFAULT`). Em desenvolvimento, reverter o commit e restaurar o schema `9.json`. Em produção, não há perda de dados no upgrade; eventual downgrade requer reinstalação limpa com restauração via exportação JSON já existente em Ajustes.
