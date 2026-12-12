# Spec — Navegação Drawer Estilo Gemini + Histórico de Conversas (LexiCage AI)

> **Status:** Aprovado para execução em 3 fases (`E44` → `E45` → `E46`).  
> **Identidade Visual:** Atelier Editorial Ancorado (6 temas dinâmicos, `theme.colors.*`, `LocalLexiTokens.current`, `LexiFonts.*`).  
> **Decisões Consolidadas (`PENDENTE-E44-01..03`):**
> - `PENDENTE-E44-01`: Alterações da `E43.1` na working tree mantidas intactas; cada fase executada isoladamente e validada via `/check`.
> - `PENDENTE-E44-02`: `PERMANENT_DRAWER_MIN_WIDTH_DP = 840.dp` (painel permanente colapsável de `280.dp` a partir de `840.dp`; `ModalNavigationDrawer` abaixo de `840.dp`).
> - `PENDENTE-E44-03`: Quando `NAV_STYLE == DOCK`, o drawer usa `drawer_tab_*`; quando `NAV_STYLE == DRAWER`, o `LexiGlassBottomDock` fica oculto e o drawer assume `tab_button_*` (`useCanonicalTabTags = true`).
> - `PENDENTE-E44-04`: Em revisão visual da Fase 1 (`29/11/2026`), foi adotada a antecipação de `NAV_STYLE` (`DOCK | DRAWER`, padrão `DRAWER`) para eliminar a barra inferior duplicada já na Fase 1, mantendo `LexiGlassBottomDock` preservado e adicionando o atalho `Plugins` (`tab_button_plugins`) no slot do drawer até a expansão da Fase 2.

## 1. Mapeamento de Símbolos Reais do Repositório (Passo 0)
- **Estado & Navegação (`BaseViewModel`):** `activeTab` (0=Léxico, 1=Conversa, 2=Escrita, 3=Ajustes, 4=Plugins), `conversas`, `activeConversaId`, `messages`, `llmConfig`, `availableGeminiModels`, `isGenerating`, `language`, `activeSessionTargetLanguage`.
- **Ações LLM (`BaseViewModel` & `LLMManager`):** `selectConversa`, `criarConversaLivre`, `excluirConversa`, `updateLlmProvider`, `selectGeminiModel`, `LLMManager.generateFreeformPrompt(...)` (reutilizado por `generateConversationTitle(...)` com `maxTokens = 2048` em nuvem).
- **Persistência (`Room v9 → v10` & `UiPreferencesRepository`):** `LexiCageDatabase`, `Conversa` (`ChatEntities.kt`), `ConversaDao` / `MensagemDao` (`ChatDao.kt`), `ChatRepository`, `UiPreferencesRepository` (`lexicage_ui_prefs`).
- **Plugins & Idiomas:** `PluginManager` (`typealias` para `PluginRegistry`), `LexiPluginContract` (`PluginContracts.kt`), `I18n.t(key, lang)`, `LanguagePresetRegistry.forCode(code)`.

## 2. Decisões Fechadas
- Histórico **100% local (Room)**. Sem sync em nuvem.
- Ações no histórico: renomear, apagar, fixar, buscar + título automático por IA. Filtro (funil): Fixadas / Com documento / idioma-alvo.
- Drawer: `ModalNavigationDrawer` abaixo de `840.dp` (`PERMANENT_DRAWER_MIN_WIDTH_DP`); painel permanente colapsável (`280.dp`, colapso persistido) a partir de `840.dp`. O `widthIn(max = 840.dp)` passa a valer só para a área de conteúdo.
- Ordem do drawer: header (título `"LexiCage AI"` em `LexiFonts.Reading` + buscar + recolher no tablet) → `"Nova conversa"` → `Léxico` → `Escrita` → seção `"Plugins"` (Fase 2, no lugar de Notebooks) → seção `"Conversas"` (cabeçalho com funil; subseções `"Fixadas"` e `"Recentes"`) → rodapé fixo: `Ajustes`.
- Plugins = atalhos que abrem o workspace. Conversas continuam independentes de plugin. O `"@"` está fora de escopo.
- Toggle `"Chat / Tarefas"`: NÃO implementar.
- Bottom Dock: mantido nas Fases 1–2. Na Fase 3 fica oculto atrás de `NAV_STYLE` (`DOCK` | `DRAWER`, padrão `DRAWER`). Não apagar o composable `LexiGlassBottomDock`.
- Visual: copiar só estrutura e ergonomia. Nada de cores ou fontes do Gemini.

## 3. Regras Inegociáveis (`docs/design-system.md` + `AGENTS.md`)
- Só `theme.colors.*`, `LocalLexiTokens.current` e `LexiFonts.*`. Nada de `Color(0x…)`, `FontFamily(…)` ou dp mágico.
- Alvos ≥ `48.dp`, clicáveis com `bouncingClickable`, `contentDescription` nos ícones.
- Sombra ≤ `elevationFloating`. Cantos 8/12/16/20.
- Novos componentes em `ui/components/` (`LexiNavigationDrawer`, `LexiDrawerItem`, `LexiProviderSelector`), registrados na tabela de `docs/design-system.md`.
- Item ativo do drawer: fundo `accentSoft`, texto `accent`, `radiusPill`.
- Strings novas só via `I18n` (PT e IT). Sem literal na UI.
- Preservar `testTag`s:
  - `tab_button_lexico`, `tab_button_escrita`, `tab_button_ajustes` e `tab_button_plugins` no item equivalente do drawer (com `useCanonicalTabTags` na Fase 3).
  - `tab_button_conversa` no cabeçalho clicável da seção `"Conversas"`.
  - `chat_sessions_button` no hambúrguer da TopBar.
  - `chat_new_free_session_btn` em `"Nova conversa"`.
  - `chat_session_item_{id}` e `chat_session_delete_{id}` nos itens do histórico.
  - `chat_ai_status_chip` no seletor de provedor (Fase 3).
- Não alterar lógica pedagógica de chat, LLM ou SRS.
- Validar nos 6 temas, em `412dp`, `360dp` e `tablet`.

## 4. Escopo das Fases

### FASE 1 (`E44`) — Drawer + Histórico
- **Dados (Room `9 → 10`, migração aditiva + teste de migração):**
  - `Conversa`: `isPinned: Boolean = false` e `titleSource: String = "DEFAULT"` (`DEFAULT` | `AUTO` | `USER`).
  - `ConversaDao`: incluir novas colunas no SELECT manual de `getAllConversasFlow` (manter `'' AS resumo`) com `ORDER BY isPinned DESC, atualizadaEm DESC`; `renameConversa(id, titulo)` (marca `USER` e NÃO altera `atualizadaEm`); `setPinned(id, pinned)` (NÃO altera `atualizadaEm`); `updateAutoTitleIfDefault(id, titulo)` (`AUTO` somente se `DEFAULT`); `searchConversaIds(query)` (`titulo LIKE` ou `EXISTS` em `mensagens.texto`, escapando `%`, `_`, `\`).
  - `Repository`/`ViewModel`: `renameConversa`, `setConversaPinned`, `searchConversas` (debounce `250 ms`) e `startNewFreeConversa()` (reusa conversa ativa livre `FREE`/`FREE_CHAT` sem mensagens; senão chama `criarConversaLivre()`).
  - Título automático: dispara após a 1ª resposta da IA em conversa livre com `titleSource == DEFAULT`; até 5 palavras no idioma da UI; `scope.launch` fora do turno; `NATIVE` usa heurística local (primeiras ~5 palavras do aluno); provedor em nuvem usa `generateConversationTitle` (delegando a `generateFreeformPrompt` com `maxTokens = 2048`); grava como `AUTO` sem nunca sobrescrever `USER`.
- **UI:**
  - `LexiNavigationDrawer` (header, Nova conversa, Léxico, Escrita, Conversas com funil/Fixadas/Recentes, Ajustes fixo no rodapé).
  - Item do histórico: bandeira, título 1 linha + ellipsis, pin se fixada, `⋮` (48dp) com Renomear (`LexiGlassModalContainer`), Fixar/Desafixar e Excluir (confirmação; só com `conversas.size > 1`).
  - Busca alternada pelo ícone do header + estado vazio compacto.
  - Filtro (`DropdownMenu`: Fixadas, Com documento, idiomas presentes) + chips com limpar.
  - `MainActivity`: drawer modal/permanente, `gesturesEnabled`, fecha em navegação, `BackHandler` fecha antes da lógica atual, oculto em `hideAppChrome`.
  - `LexiTopBar`: `onOpenDrawer: (() -> Unit)? = null` (hambúrguer 48dp com `chat_sessions_button` nos modos `FULL` e `COMPACT`, oculto com painel permanente expandido).
  - `ConversaScreen`: remove `FolderOpen` e `chat_sessions_modal` e callbacks sem uso (`onSelectConversa`, `onCreateFreeConversa`, `onDeleteConversa`).

### FASE 2 (`E45`) — Plugins no Drawer
- Seção `"Plugins"` com os instalados (`isPinnedToTopBar` primeiro, máx. 5, `key = id`), usando `iconForPlugin(id)` e `plugin.title(lang)`, abrindo workspace + fechando drawer.
- `"Ver todos (N)"` e `"Explorar plugins"` abrem aba 4 (loja). Sem plugin instalado, só `"Explorar plugins"`.

### FASE 3 (`E46`) — TopBar, Entrada e Dock
- `LexiProviderSelector` (`chat_ai_status_chip`) na TopBar da aba Conversa (Gemini submenu, Custom, Ollama, Offline), desabilitado durante `isGenerating`, extraindo `isAiConfigured` e `aiProviderLabel` para helper reutilizável e removendo chip do header do chat.
- Botão nova conversa na TopBar da aba Conversa.
- `ChatInputBar` com `+` (`48dp`, `chat_attach_button`), garantindo ≥ `140dp` ao campo em `360dp`.
- Estado vazio do chat: saudação centralizada (ícone `AutoStories` em `accent` + frase em Lora via `I18n`), sem card.
- `NAV_STYLE` (`DOCK` | `DRAWER`, padrão `DRAWER`) ocultando `LexiGlassBottomDock` quando `DRAWER` e atualizando testes.
