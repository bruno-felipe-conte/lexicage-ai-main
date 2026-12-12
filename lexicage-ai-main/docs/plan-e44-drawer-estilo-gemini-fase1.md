# Plano da Etapa 44 (`E44`) — Fase 1: Navigation Drawer Estilo Gemini + Histórico de Conversas

> **Spec de origem:** [docs/specs/drawer-estilo-gemini.md](specs/drawer-estilo-gemini.md)  
> **ADR:** [docs/adr/0035-navegacao-drawer-estilo-gemini-e-historico-conversas.md](adr/0035-navegacao-drawer-estilo-gemini-e-historico-conversas.md)  
> **Requisitos cobertos:** `RF-99`, `RF-100`, `RF-101`, `RF-102`, `RF-103`, `RF-104`, `RF-105`, `RNF-37`, `RNF-38`

## 1. Arquitetura e Fluxo de Dados

```mermaid
flowchart TD
    TopBar["LexiTopBar (chat_sessions_button)"] -->|abre/expande| Shell["MainActivity (LexiCageApp)"]
    Shell -->|"< 840dp"| ModalDrawer["ModalNavigationDrawer"]
    Shell -->|">= 840dp"| PermDrawer["Painel Permanente 280dp (colapsável)"]
    ModalDrawer --> DrawerUI["LexiNavigationDrawerContent + LexiDrawerItem"]
    PermDrawer --> DrawerUI
    DrawerUI -->|"Nova conversa / Selecionar / Renomear / Fixar / Excluir / Buscar / Filtrar"| VM["BaseViewModel"]
    DrawerUI -->|"Navegar abas (0, 1, 2, 3)"| VM
    VM -->|debounce 250ms / CRUD| Repo["ChatRepository"]
    VM -->|colapso persistido| UiPrefs["UiPreferencesRepository"]
    Repo -->|Room v10| Dao["ConversaDao / MensagemDao"]
    Repo -->|"1ª resposta IA em conversa livre (scope.launch)"| TitleGen["LLMManager.generateConversationTitle / Heurística NATIVE"]
    TitleGen -->|"UPDATE WHERE titleSource='DEFAULT'"| Dao
```

## 2. Slots Previstos para Próximas Etapas
- **Slot Fase 2 (`E45`):** Seção `"Plugins"` dentro de `LexiNavigationDrawerContent` (entre `Escrita` e `"Conversas"`), consumindo `PluginRegistry.plugins` e `openPluginWorkspace`.
- **Slot Fase 3 (`E46`):** `LexiProviderSelector` (`chat_ai_status_chip`) e botão nova conversa na `LexiTopBar`; `ChatInputBar` com `+`; `useCanonicalTabTags = true` + `NAV_STYLE` (`DOCK` | `DRAWER`) em `MainActivity`.

## 3. Tabela das 5 Fronteiras

| Operação | Leitura | Tempo | Estado | Módulo | Ciclo |
|---|---|---|---|---|---|
| `renameConversa` / `setPinned` | `conversas` | `Dispatchers.IO` | `titleSource='USER'` / `isPinned`; `atualizadaEm` intacto | `ChatRepository` → `ConversaDao` | Persiste em Room; idempotente |
| Auto-título pós-1ª resposta IA | `Conversa` + 1ª msg | Assíncrono `scope.launch` fora do turno | Atualiza só se `titleSource='DEFAULT'` | `ChatRepository` → `LLMManager` | Falha logada em WARN; nunca quebra turno |
| `startOrReuseFreeConversa` | `activeConversa` + `countMensagens` | `viewModelScope.launch` | Reusa livre vazia (`FREE`/`FREE_CHAT`, 0 msgs) | `BaseViewModel` → `ChatRepository` | Evita sessões vazias repetidas |
| Busca no histórico | `searchConversaIds` | Debounce `250ms` | `drawerSearchQuery` / `drawerSearchResultIds` | `BaseViewModel` → `ChatRepository` | Limpa ao fechar busca |
| Colapso do drawer tablet | `lexicage_ui_prefs` | `SharedPreferences.apply()` | `isDrawerCollapsed` | `BaseViewModel` → `UiPreferencesRepository` | Persiste entre sessões |

## 4. Tarefas (1 commit lógico por fatia)
- **T1:** Documentação (`specs/drawer-estilo-gemini.md`, `adr/0035`, `plan-e44`, `01-requisitos.md`, `02-roadmap.md`, `threat-model.md`, `design-system.md`).
- **T2:** Dados Room `9 → 10` (`Conversa`, `MIGRATION_9_10`, `ConversaDao`, `MensagemDao`, `UiPreferencesRepository`).
- **T3:** Domínio (`LLMManager.generateConversationTitle` + `buildLocalHeuristicTitle`, `ChatRepository` + `BaseViewModel`).
- **T4:** UI (`I18n` PT/IT, `LexiDrawerItem`, `LexiNavigationDrawer`).
- **T5:** Integração (`LexiTopBar`, `MainActivity`, remoção de `chat_sessions_modal` em `ConversaScreen`).
- **T6:** Testes (`DrawerHistoryE44Test`, `DrawerUiE44Test`, ajuste documentado dos 3 testes de `ConversaScreen`), `check_design.sh`, build/testes Gradle e capturas em `412dp`, `360dp` e `tablet` (claro/escuro).
