# Plano de Execução da Etapa 52 (`E52`): Ponte de Estudo em LLM Externa (Prompt Dinâmico + Importador JSON `lexicage_sync_v1`)

> **Fase:** `/plan` → `/build` (Modo `/auto-process`)  
> **Base:** `e51-fechada` (`ad84aa1`, Room `v12`)  
> **ADR:** [`docs/adr/0042-ponte-estudo-llm-externa-prompt-e-json-sync-v1.md`](adr/0042-ponte-estudo-llm-externa-prompt-e-json-sync-v1.md)  
> **Contrato:** [`docs/contratos/lexicage-sync-v1.md`](contratos/lexicage-sync-v1.md)  
> **Requisitos:** `RF-133`, `RF-134`, `RF-135`, `RF-136`, `RNF-46`

---

## 1. Arquitetura & Fluxo de Dados

```mermaid
flowchart LR
    UI_ENTRY["+ Conteúdo / Config > Dados"] --> DIALOG["ExternalLlmSyncDialog\n(Aba Prompt | Aba Importar JSON)"]
    DIALOG -->|opções de contexto| VM["BaseViewModel"]
    VM -->|idioma + meta + difíceis + top 5 erros| BUILDER["ExternalLlmPromptBuilder\n(SensitiveDataRedactor)"]
    BUILDER -->|prompt + /exportar| CLIP["Clipboard / LLM Externa"]

    CLIP -->|JSON lexicage_sync_v1| DIALOG
    DIALOG -->|rawInput| PARSER["ExternalLlmSyncParser\n(<=256KB, markdown-safe, sanitização)"]
    PARSER -->|ExternalSyncPayload| MGR["ExternalLlmSyncManager\n(Dispatchers.IO)"]
    MGR -->|dry-run + checa duplicata| DIALOG
    DIALOG -->|itens aprovados| MGR
    MGR -->|merge conservador| ROOM["Room v12 (lemas, usos_palavra,\nerros_gramatica, conversas, tetris)"]
    MGR -->|sessionKey / contentHash| PREFS["SharedPreferences\n(idempotência max 200)"]
```

- **Isolamento modular:** Novo pacote `com.example.data.sync` (`ExternalLlmSyncModels`, `ExternalLlmPromptBuilder`, `ExternalLlmSyncParser`, `ExternalLlmSyncManager`) + componente único `ExternalLlmSyncDialog.kt`.
- **Dependência unidirecional:** `UI → BaseViewModel → com.example.data.sync → Room/Repositories`.
- **Slot aberto (`E53+`):** `ExternalLlmSyncManager` preparado para receber importação direta de transcrições/resumos estruturados sem alterar contratos públicos.

---

## 2. Tabela das 5 Fronteiras

| Fronteira | Definição em `E52` |
| :--- | :--- |
| **Leitura** | Prompt lê apenas `StateFlow`s em RAM (`dailySlots`, `lemmas`, `errosRecorrentes`, `userLanguagesState`). Dry-run consulta `LemaDao.getLemaByLanguageAndWord` e `SharedPreferences` em `Dispatchers.IO`. |
| **Tempo** | Geração do prompt instantânea (`< 2ms` em memória); parsing + dry-run + commit em `Dispatchers.IO` sem bloquear a Main Thread (`60/120 FPS`). |
| **Estado** | Modelos `@Immutable` (`ExternalSyncDryRunPreview`, `ExternalSyncCommitResult`). Estado do modal preservado com `rememberSaveable` para a aba ativa/JSON colado; gravação oficial ocorre somente após confirmação explícita do usuário. |
| **Módulo** | `com.example.data.sync` isolado + `ExternalLlmSyncDialog.kt`; pontos de entrada opcionais em `AddContentSheetDialog.kt`, `DataSettingsSummaryCard` (`SettingsCategorySubScreens.kt`) e `MainActivity.kt`. |
| **Ciclo** | Coroutines de `commitSync` vinculadas a `viewModelScope` (não cancelam se o modal fechar durante gravação); `wipeAllUserData()` limpa histórico de deduplicação em `clearImportedHistory()`. |

---

## 3. Threat Model (STRIDE + MASVS)

- **Spoofing / Tampering (Prompt Injection & JSON Malformado):** Limite de `256 KB`, teto `100` palavras / `50` erros, remoção de tags HTML/XML e caracteres de controle, rejeição de schemas desconhecidos.
- **Information Disclosure (Privacidade / LGPD):** `ExternalLlmPromptBuilder` jamais inclui chaves de API ou histórico completo e aplica `SensitiveDataRedactor.redact(...)`.
- **Repudiation / Duplicação:** Registro de `sessionKey` e `contentHash` (SHA-256) impede duplicar revisões/usos se o mesmo JSON for colado duas vezes; falhas registradas em `AppErrorReporter`.
- **Integrity (Proteção FSRS):** Merge conservador nunca rebaixa `MASTERED` (`retentionState >= 3`) nem sobrescreve traduções existentes.

---

## 4. Tarefas Atômicas (1 Commit / Fatia)

1. **T1 (Docs):** Contrato `lexicage-sync-v1.md`, `ADR 0042`, `plan-e52`, `01-requisitos.md`, `02-roadmap.md`, `threat-model.md`.
2. **T2 (Domínio `com.example.data.sync`):** `ExternalLlmSyncModels.kt`, `ExternalLlmPromptBuilder.kt`, `ExternalLlmSyncParser.kt`, `ExternalLlmSyncManager.kt`.
3. **T3 (ViewModel):** Integração em `BaseViewModel.kt` + limpeza em `wipeAllUserData()`.
4. **T4 (UI Liquid Glass & Acessos):** `ExternalLlmSyncDialog.kt`, `AddContentSheetDialog.kt`, `SettingsCategorySubScreens.kt`, `AjustesScreen.kt`, `MainActivity.kt`.
5. **T5 (Testes, Design Guard & Fechamento):** `ExternalLlmSyncE52Test.kt`, `scripts/check_design.sh`, `:app:testDebugUnitTest :app:assembleDebug`, `/check`, `/act` e tag `e52-fechada`.
