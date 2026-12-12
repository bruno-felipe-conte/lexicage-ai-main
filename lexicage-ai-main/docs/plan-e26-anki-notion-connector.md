# Plano Técnico — Etapa 26 (`E26`): AnkiNotionConnector — Exportação `.tsv` Real via SAF, Filtros & Webhook Confiável

> **Requisitos Cobertos:** `RF-57`, `RF-58`, `RNF-22`, `RNF-23`, `RNF-24`, `RNF-25`  
> **Dependência:** `e25-fechada`  

## 1. Arquitetura & Contratos
- **Novo componente isolado:** `com.example.data.plugins.AnkiNotionSyncManager`
  - `buildAnkiTsvPayload(lemmas, filterMode)`: gera TSV formatado com `#separator:tab`, `#html:true`, `#tags column:4`, com sanitização de tabulações e quebras de linha em campos de texto.
  - `filterLemmas(lemmas, filterMode, languageCode)`: filtros por status (`ALL`, `DUE_FOR_REVIEW` [estágio 1 ou 2], `MASTERED` [estágio 3+]) e idioma.
  - `testWebhookConnection(httpClient, url)`: envio de ping leve (head ou probe POST JSON) com validação estrita de protocolo seguro `https://`.
  - `sendWebhookWithRetry(httpClient, url, payload, maxRetries = 2)`: execução com retry automático exponencial para códigos transitórios 5xx e timeouts.
  - `SyncHistoryRecord`: modelo imutável (timestamp, lemmaCount, httpStatus, message) persistido em `SharedPreferences`.
- **Graduação no Catálogo:**
  - `PluginRegistry.kt`: `PLUGIN_ANKI_NOTION` graduado para `isExperimental = false` e versão `3.0.0`.
- **UI Compose no `AnkiNotionConnectorWorkspace.kt`:**
  - Botão de exportação direta `.tsv` via SAF `ActivityResultContracts.CreateDocument("text/tab-separated-values")`.
  - Seletor de filtro segmentado (Todos, Em Revisão, Dominados) com alvos $\ge 48\,\text{dp}$.
  - Botão "Testar Conexão Webhook" e banner de histórico da última sincronização.

## 2. Tabela das 5 Fronteiras
| Fronteira | Definição na E26 |
| :--- | :--- |
| **Leitura** | Lemas da sessão `bridge.lemmas` + configurações de webhook em `PluginRegistry`. |
| **Tempo** | Chamadas de rede em `Dispatchers.IO` com timeout de 10s e 2 retries; exportação SAF em IO. |
| **Estado** | Histórico leve do último sync persistido em `SharedPreferences` (`lexicage_plugins_store_v2`); zero Room migrations (`RNF-22`). |
| **Módulo** | Lógica de payload, retry e filtros isolada em `AnkiNotionSyncManager` sem dependências Android de UI. |
| **Ciclo** | `Response.close()` garantido em blocos `.use`; URLs não-https rejeitadas na borda antes de qualquer socket. |

## 3. Threat Model (STRIDE resumido)
- **Segurança de Rede (SSRF / Cleartext Traffic):** Apenas URLs iniciadas com `https://` são aceitas; tráfego em texto claro `http://` é estritamente rejeitado com aviso visual.
- **Injeção de Caracteres / Format Breakout:** Caracteres de tabulação (`\t`) e quebra de linha (`\n`, `\r`) nos campos do lema são convertidos/escapados para `<br>` e espaços para evitar quebra de colunas no parser do Anki.
