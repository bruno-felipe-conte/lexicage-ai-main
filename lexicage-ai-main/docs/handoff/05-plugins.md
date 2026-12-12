# LexiCage AI — Área 05: Loja de Plugins, PluginRegistry, LexiCoreBridge e Workspaces (Handoff 05)

> **Pré-requisito:** Leia junto com [`./00-arquitetura-global-e-navegacao.md`](./00-arquitetura-global-e-navegacao.md).  
> **Escopo:** Aba **Plugins** (`activeTab == 4`), catálogo `PluginRegistry`, barramento reativo `LexiCoreBridge`, modal `ActivePluginWorkspaceModal` e os 13 workspaces registrados (+ 1 fallback legado).

---

## 1. Estado Atual (Única Fonte da Verdade)

### 1.1 Fluxo Loja → Registry → Workspace Modal → Bridge

```mermaid
flowchart TD
    Store["PluginStoreScreen (plugin_store_screen)"] --> Tabs["plugin_tab_catalog | plugin_tab_installed"]
    Store --> Search["plugin_search_input"]
    Store --> Filters["plugin_filter_ALL / INSTALLED / AVAILABLE / STUDY / AUDIO / CONNECTORS"]
    Store --> List["LazyColumn (rememberLazyListState + reset ao trocar aba/filtro)"]
    List --> Sections["study_intent_header_intent + plugin_card_id"]

    Sections --> Actions["button_install / button_open / button_pin / button_uninstall"]
    Actions --> Modal["ActivePluginWorkspaceModal (active_plugin_workspace_id)"]
    Modal --> CloseBtn["button_close_plugin_workspace"]
    Modal --> EvBanner["lexi_core_bridge_event_banner"]
    Modal --> Router["RenderPluginContractContent (when pluginId -> 12 workspaces + fallback)"]

    Router --> Bridge["LexiCoreBridge (activeTargetLanguage / onAdvanceRetention / onFailRetention / onSpeakText / events)"]
    Bridge --> VM["BaseViewModel -> LexiCageDatabase + LemmaCacheDatabase + SpeechManager"]
```

### 1.2 Inventário Canônico dos 13 Plugins Registrados (+ Fallback)

| # | Constante (`PluginRegistry`) | Categoria | Workspace (`ui/screens/plugins/`) | Idioma do Acervo |
| :-: | :--- | :--- | :--- | :--- |
| 1 | `PLUGIN_STORIE_STUDIO` *(Pré-instalado V2)* | `STUDY_TOOL` | `StorieFilosofiaWorkspace` | 🇮🇹 Acervo IT (`LemmaCacheDatabase` v2) |
| 2 | `PLUGIN_FLASHCARDS` | `STUDY_TOOL` | `FSRSFlashcardsWorkspace` | Dinâmico (lemas do Room) |
| 3 | `PLUGIN_VOCABOLARIO` | `STUDY_TOOL` | `VocabolarioExplorerWorkspace` | Dinâmico (lemas do Room) |
| 4 | `PLUGIN_DIALOGHI` | `STUDY_TOOL` | `DialoghiContextualWorkspace` | Gerativo / contextual |
| 5 | `PLUGIN_ITALIAN_READER` | `STUDY_TOOL` | `ItalianArticleReaderWorkspace` | 🇮🇹 Acervo IT |
| 6 | `PLUGIN_SOCRATIC_CAGE` | `STUDY_TOOL` | `SocraticCageRoleplayWorkspace` | Gerativo / cenários base IT |
| 7 | `PLUGIN_GRADED_STORY` | `STUDY_TOOL` | `GradedStorytellerWorkspace` | Gerativo / bilíngue |
| 8 | `PLUGIN_IMITAZIONE` | `AUDIO_IMMERSION` | `ImitazioneShadowingWorkspace` | 🇮🇹 Acervo IT |
| 9 | `PLUGIN_LYRIC_SYNC` | `AUDIO_IMMERSION` | `LyricWordSyncWorkspace` | 🇮🇹 Acervo IT |
| 10 | `PLUGIN_SHADOWING_LAB` | `AUDIO_IMMERSION` | `ShadowingProsodyLabWorkspace` | 🇮🇹 Acervo IT |
| 11 | `PLUGIN_ANKI_NOTION` | `CONNECTOR` | `AnkiNotionConnectorWorkspace` | Dinâmico (exige `https://` + `SecretCipher`) |
| 12 | `PLUGIN_OBSIDIAN_VAULT` | `CONNECTOR` | `ObsidianVaultSyncWorkspace` | Dinâmico (exportação SAF `.md`) |
| 13 | `PLUGIN_GOOGLE_DOCS` *(EXPERIMENTAL)* | `CONNECTOR` | `GoogleDocsConnectorWorkspace` | Dinâmico (OAuth 2.0, escopo `drive.file`) |
| — | *(fallback `else` em `RenderPluginContractContent`)* | — | `Flashcards3Plus2Workspace` | Fallback legado para ID não mapeado |

### 1.2b Contratos Escritos (ADR + RF) — Fase 6

| Plugin | ADR | RF |
| :--- | :--- | :--- |
| `PLUGIN_VOCABOLARIO` | [ADR-0059](../adr/0059-plugin-vocabolario-contrato-e-integracao-chat.md) | RF-231 |
| `PLUGIN_IMITAZIONE` | [ADR-0060](../adr/0060-plugin-imitazione-contrato-e-integracao-chat.md) | RF-232 |
| `PLUGIN_DIALOGHI` | [ADR-0061](../adr/0061-plugin-dialoghi-contrato-e-integracao-chat.md) | RF-233 |
| `PLUGIN_ITALIAN_READER` | [ADR-0062](../adr/0062-plugin-leitor-artigos-contrato-e-integracao-chat.md) | RF-234 |
| `PLUGIN_SOCRATIC_CAGE` | [ADR-0063](../adr/0063-plugin-roleplay-socratico-contrato-e-integracao-chat.md) | RF-235 |
| `PLUGIN_GRADED_STORY` | [ADR-0064](../adr/0064-plugin-contos-graduados-contrato-e-integracao-chat.md) | RF-236 |
| `PLUGIN_SHADOWING_LAB` | [ADR-0065](../adr/0065-plugin-shadowing-lab-contrato-e-integracao-chat.md) | RF-237 |

### 1.3 Comportamento Vigente
- **Scroll da Loja (`PluginStoreScreen`):** usa `rememberLazyListState()` com `LaunchedEffect(selectedMainTab, selectedFilter) { listState.scrollToItem(0) }`.
- **Idioma da sessão (`LexiCoreBridge › activeTargetLanguage`):** propagado a partir de `MainActivity › activeSessionTargetLanguage`; cards de plugins de acervo italiano exibem `• 🇮🇹 Acervo IT` quando `activeTargetLanguage != "it"`.
- **Segurança de conectores:** `AnkiNotionConnectorWorkspace` e `PluginRegistry › updateNotionWebhookUrl` exigem `https://` na borda e persistem `notion_webhook_url` cifrado via `SecretCipher`.

---

## 2. Backlog da Área Plugins

| ID | Pri | Item | Critério de Pronto |
| :--- | :---: | :--- | :--- |
| `PLG-01` | P1 | Refatorar `PluginDescriptor` para incluir `status: PluginStatus (STABLE / EXPERIMENTAL)`, `supportedLanguages: Set<String>?` e `content: @Composable (LexiCoreBridge, ThemeConfig) -> Unit`, movendo o registry para `Map<String, PluginDescriptor>` | Elimina `when (pluginId)` + `else` silencioso (`Flashcards3Plus2Workspace`), remove lista fixa de badge IT e permite `prefs` in-memory nos testes |
| `PLG-02` | P1 | Propagar `bridge.activeTargetLanguage` para os prompts dos workspaces gerativos (`GradedStoryteller`, `SocraticCageRoleplay`, `DialoghiContextual`) | Workspaces gerativos respondem no idioma da sessão ativa |
| `PLG-03` | P2 | Triagem I-08: marcar `AnkiNotionConnector`, `ObsidianVaultSync` e `LyricWordSync` como `EXPERIMENTAL` atrás de flag na Loja | Plugins experimentais ocultos por padrão ou filtráveis por flag |

---

## 3. Arquivos, Símbolos e `testTag` Canônicas

| Símbolo | `testTag` | Papel |
| :--- | :--- | :--- |
| `PluginStoreScreen` (Loja) | `plugin_store_screen`, `plugin_tab_catalog`, `plugin_tab_installed`, `plugin_search_input`, `plugin_filter_${filter}`, `study_intent_header_${intent}`, `plugin_card_${id}`, `plugin_status_badge_${id}` | Navegação, busca, filtros e cards do catálogo |
| `PluginStoreScreen` (Ações) | `button_install_plugin_${id}`, `button_open_plugin_${id}`, `button_pin_plugin_${id}`, `button_uninstall_plugin_${id}` | Ciclo de vida dos plugins |
| `PluginStoreScreen › ActivePluginWorkspaceModal` | `active_plugin_workspace_${id}`, `button_close_plugin_workspace`, `lexi_core_bridge_event_banner` | Modal de workspace e telemetria do EventBus |
| `AnkiNotionConnectorWorkspace` | `connector_tab_anki`, `connector_tab_notion`, `button_copy_connector_payload` | Exportação TSV/Anki e webhook HTTPS Notion |
