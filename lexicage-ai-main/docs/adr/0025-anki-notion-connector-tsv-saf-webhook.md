# ADR-0025: AnkiNotionConnector — Exportação .tsv via SAF, Filtros SRS e Webhook com Retry

- **Data:** 2026-11-25
- **Status:** Aceita
- **Etapa:** Etapa 26 (`e26-fechada`)
- **Requisitos Vinculados:** `RF-57`, `RF-58`, `RNF-22`, `RNF-23`, `RNF-24`, `RNF-25`

## Contexto
O plugin de conectividade `connector_anki_notion` foi introduzido inicialmente no catálogo como experimental (`isExperimental = true`), exportando uma prévia básica de cartões e acionando webhooks sem tolerância a falhas temporárias de rede nem feedback de testes de conexão. Para graduar o plugin para produção (`v2.0.0`), é necessário oferecer exportação de arquivos `.tsv` formatados diretamente para o AnkiDroid/Anki Desktop via Storage Access Framework (SAF), permitir segmentação por status SRS (todos, para revisão, dominados) e blindar as requisições de Webhook com probe de teste e retry automático exponencial.

## Decisão
1. **Gerenciador Desacoplado `AnkiNotionSyncManager` (`com.example.data.plugins`):**
   - Implementa `buildAnkiTsv` com cabeçalhos padrão Anki (`#separator:tab`, `#html:true`, `#tags column:4`) e sanitização estrita de caracteres de controle (`\t`, `\r\n` -> `<br>`), prevenindo corrupção de colunas no parser do Anki.
   - Fornece filtro SRS de 3 vias (`ALL`, `DUE_REVIEW` [estágios 1-2], `MASTERED` [estágio 3+]).
2. **Exportação Real `.tsv` via SAF (`RF-57`):**
   - Interface `AnkiNotionConnectorWorkspace` equipada com `ActivityResultContracts.CreateDocument("text/tab-separated-values")`, permitindo ao usuário gravar diretamente o baralho em qualquer pasta do dispositivo ou nuvem.
3. **Webhook Confiável com Teste de Conexão e Retry Exponencial (`RF-58`):**
   - Validação de borda que bloqueia tráfego em texto claro `http://`, exigindo estritamente `https://`.
   - Botão "Testar Conexão Webhook" com ping JSON leve.
   - Mecanismo `sendWebhookWithRetry` com até 2 tentativas automáticas e backoff exponencial em erros 5xx ou falhas de I/O.
   - Histórico da última sincronização (`SyncHistoryRecord`) salvo em `SharedPreferences`.
4. **Graduação no Catálogo:**
   - `PLUGIN_ANKI_NOTION` é graduado para a versão estável `"3.0.0"` (`isExperimental = false`).
5. **Zero Migrations Room (`RNF-22`):**
   - Nenhuma tabela Room é alterada; todo o histórico leve reside em `SharedPreferences`.

## Consequências
- Os usuários agora podem exportar baralhos segmentados por nível de retenção diretamente para o Anki.
- A sincronização com Notion/Zapier/n8n torna-se resiliente a instabilidades transitórias de rede.
- Cobertura total com testes unitários e Compose via `AnkiNotionConnectorE26Test`.
