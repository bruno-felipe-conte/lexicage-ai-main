# ADR-0024: Obsidian Vault Sync via SAF (OpenDocumentTree), Notas Atômicas e Sincronização Incremental Segura

- **Data:** 2026-11-25
- **Status:** Aceita
- **Etapa:** Etapa 25 (`e25-fechada`)
- **Requisitos Vinculados:** `RF-55`, `RF-56`, `RNF-22`, `RNF-23`, `RNF-24`, `RNF-25`

## Contexto
O plugin Obsidian Vault Sync (`connector_obsidian_vault`) operava anteriormente como módulo experimental (`isExperimental = true`), utilizando um campo de texto livre para caminho de diretório e gerando um único arquivo Markdown acumulado ou cópia para área de transferência. Usuários do Obsidian exigem uma estrutura de "Vault Atômico" (1 arquivo `.md` por nota/lema com YAML frontmatter e wikilinks `[[...]]`) e necessitam de sincronização segura via Storage Access Framework (SAF) sem risco de sobrescrever suas anotações manuais preexistentes.

## Decisão
1. **Módulo Desacoplado `ObsidianVaultExporter` (`com.example.data.plugins`):**
   - Implementa a montagem de notas atômicas em Markdown contendo metadados YAML canônicos (`lemma`, `stage_3plus2`, `pareto_tier`, `frequencia_obra`) e o marcador explícito `lexicage_managed: true`.
   - Adiciona wikilinks cruzados `[[...]]` para conectar lemas relacionados no grafo de conhecimento do Obsidian.
2. **Sincronização Incremental com Salvaguarda de Notas Manuais (`RF-56`):**
   - Ao executar `syncVaultSaf`, o exportador verifica se arquivos existentes com o mesmo nome (`[lemma].md`) contêm o marcador `lexicage_managed: true`.
   - Caso positivo, o arquivo é atualizado de forma idempotente com os dados mais recentes do lema.
   - Caso negativo (nota criada manualmente pelo usuário), a sincronização preserva o arquivo intacto (`skippedManualCount`), garantindo zero perda de dados.
3. **Seleção Real de Diretório via SAF `OpenDocumentTree` (`RF-55`):**
   - Interface `ObsidianVaultSyncWorkspace` equipada com launcher SAF `ActivityResultContracts.OpenDocumentTree` e captura persistível de permissão (`takePersistableUriPermission`).
   - A URI da árvore é mantida em `SharedPreferences` via `bridge.obsidianVaultUri`.
4. **Graduação do Plugin no Catálogo:**
   - `PLUGIN_OBSIDIAN_VAULT` é graduado para a versão estável `"2.0.0"` (`isExperimental = false`).
5. **Zero Migrations Room (`RNF-22`):**
   - Nenhuma tabela Room é alterada; todo o fluxo opera sobre o catálogo de lemas em memória e SAF on-device.

## Consequências
- Integração de alta fidelidade com o Obsidian sem necessitar de permissões de armazenamento legado (`MANAGE_EXTERNAL_STORAGE`).
- Sincronização incremental atômica resiliente e segura contra perda de notas manuais.
- Módulo 100% testado por `ObsidianVaultSyncE25Test` com conformidade visual WCAG 2.2 AA.
