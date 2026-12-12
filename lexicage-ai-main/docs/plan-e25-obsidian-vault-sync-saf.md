# Plano Técnico — Etapa 25 (`E25`): Obsidian Vault Sync via SAF (`OpenDocumentTree`) & Notas Atômicas Incrementais

> **Requisitos Cobertos:** `RF-55`, `RF-56`, `RNF-22`, `RNF-23`, `RNF-24`, `RNF-25`  
> **Dependência:** `e24-fechada`  
> **Biblioteca Oficial Confirmada:** `androidx.documentfile:documentfile:1.0.1`

## 1. Arquitetura & Contratos
- **Novo componente isolado:** `com.example.data.plugins.ObsidianVaultExporter`
  - `buildAtomicNoteContent(target, all)`: frontmatter YAML contendo `lexicage_managed: true`, `stage_3plus2`, `pareto_tier`, `frequencia_obra` e wikilinks `[[...]]`.
  - `isLexiCageManagedNote(content)`: detecta presença da chave canônica `lexicage_managed: true`.
  - `syncVaultSaf(context, treeUri, lemmas)`: sincronização incremental em lote via `DocumentFile`, criando arquivos `[lemma].md`, atualizando notas gerenciadas e preservando estritamente notas manuais do usuário sem sobrescrevê-las (`RF-56`).
- **Graduação no Catálogo:**
  - `PluginRegistry.kt`: `PLUGIN_OBSIDIAN_VAULT` graduado com `isExperimental = false`.
- **UI Compose no `ObsidianVaultSyncWorkspace.kt`:**
  - Launcher SAF `ActivityResultContracts.OpenDocumentTree` com persistência de permissão `takePersistableUriPermission`.
  - Alvos interativos $\ge 48\,\text{dp}$, badges de status e pré-visualização Liquid Glass.

## 2. Tabela das 5 Fronteiras
| Fronteira | Definição na E25 |
| :--- | :--- |
| **Leitura** | Lista de lemas `bridge.lemmas` em memória + notas existentes no diretório SAF do Obsidian via `contentResolver`. |
| **Tempo** | Sincronização em `Dispatchers.IO` assíncrono; UI responsiva com feedback imediato. |
| **Estado** | URI da pasta persistida em `SharedPreferences` via `bridge.obsidianVaultUri`; zero migrations em Room (`RNF-22`). |
| **Módulo** | `ObsidianVaultExporter` puro em `com.example.data.plugins`, testável de forma unitária sem Compose. |
| **Ciclo** | Fluxos de IO fechados em blocos `.use`; permissão SAF persistida graciosamente com tratamento de exceções. |

## 3. Threat Model (STRIDE resumido)
- **Integridade / Perda de Dados (Tampering / Data Loss):** Notas manuais do usuário não são sobrescritas; apenas notas marcadas como `lexicage_managed: true` recebem atualização incremental.
- **Negação de Serviço / Path Traversal:** Caracteres especiais em lemas (`/ \ : * ? " < > |`) são sanitizados para `_` antes de gerar nomes de arquivos.
