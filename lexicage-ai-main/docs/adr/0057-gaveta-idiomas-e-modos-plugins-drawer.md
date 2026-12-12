# ADR 0057 — Gaveta de Idiomas Reutilizável e Modos de Exibição de Plugins no Drawer

- **Data:** 2026-12-08
- **Status:** Aceita
- **Contexto:** Os seletores de idioma distribuídos entre Ajustes (`StudyLanguagesManagerCard`), Chat (`Corrigir idioma desta sessão`), Colar Texto (`ImportTextDialog`) e Importar Arquivo (`MainActivity`) renderizavam listas abertas de botões/pílulas, poluindo a tela e multiplicando elementos clicáveis simultâneos. Além disso, a seção de Plugins no menu lateral (`LexiNavigationDrawerContent`) possuía apenas rolagem horizontal fixa, sem opção de recolhimento ou rolagem vertical conforme a preferência do usuário.

## Decisão

1. **Componente canônico `LexiLanguageDrawerSelector`:**
   - Todos os seletores de idioma passam a usar uma gaveta expansível inline (acordeão) com cabeçalho >= 48dp exibindo o idioma selecionado (ou placeholder) e lista vertical rolável (`heightIn(max = 260.dp)`) que expande ao toque e recolhe automaticamente após seleção.
   - Em `StudyLanguagesManagerCard`, tanto a troca/remoção dos idiomas já adicionados quanto a adição de novos idiomas predefinidos usam gavetas expansíveis inline (`study_active_language_drawer_toggle` e `study_add_language_drawer_toggle`).

2. **Três modos configuráveis para Plugins no Drawer (`DrawerPluginsLayout`):**
   - `EXPANDABLE_DRAWER` (**Gaveta de seleção**, padrão inicial): exibe um cabeçalho compacto `"Plugins"` (`drawer_plugins_expand_toggle`) recolhido por padrão que expande inline os plugins instalados e `"Todos"`.
   - `HORIZONTAL_SCROLL` (**Rolagem horizontal**): faixa horizontal (`LazyRow`) tradicional.
   - `VERTICAL_SCROLL` (**Rolagem vertical**): lista vertical rolável (`LazyColumn` com `heightIn(max = 196.dp)`).
   - A escolha é persistida em `UiPreferencesRepository` (`drawer_plugins_layout`) e configurável em **Ajustes → Aparência → Plugins no menu lateral (Drawer)**.

## Consequências

- Redução significativa de ruído visual e scroll excessivo em telas e modais com 11+ idiomas.
- Preservação de todos os `testTag`s internos das opções (`add_builtin_lang_*`, `chat_lang_override_*`, `import_lang_chip_*`, `drawer_plugin_item_*`, `tab_button_plugins`/`drawer_tab_plugins`), exigindo apenas expandir a gaveta antes de clicar em fluxos automatizados que utilizam o modo padrão `EXPANDABLE_DRAWER`.
- Conformidade mantida com tokens do Design System Atelier Editorial Ancorado (`LocalLexiTokens.current`, `LexiFonts`, `bouncingClickable`, alvos >= 48dp).
