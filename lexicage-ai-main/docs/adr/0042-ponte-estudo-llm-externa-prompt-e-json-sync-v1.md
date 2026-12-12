# ADR 0042 — Ponte de Estudo em LLM Externa (Gerador de Prompt + Importador JSON `lexicage_sync_v1`)

- **Data:** 01/12/2026
- **Status:** Aceito (Etapa `E52` via `/auto-process`)
- **Requisitos:** `RF-133`, `RF-134`, `RF-135`, `RF-136`, `RNF-46`
- **Contrato:** [`docs/contratos/lexicage-sync-v1.md`](../contratos/lexicage-sync-v1.md)

## Contexto
Quando o usuário estuda idiomas em LLMs externas (ChatGPT, Claude, Gemini Web ou similares) fora do aplicativo, o vocabulário descoberto, as revisões práticas, os usos corretos e os erros gramaticais ficam isolados da base local Room do LexiCage AI (`v12`). O app já possuía apenas exportação unilateral (`exportAsJson`, Anki TSV) e ingestão de texto bruto (`ImportTextDialog`), sem um contrato estruturado de retorno de progresso externo.

## Opções Consideradas
- **Opção A (Escolhida):** Ponte completa em domínio dedicado (`com.example.data.sync`) com gerador dinâmico de prompt (idioma ativo + checkboxes opcionais de meta do dia, palavras difíceis e top 5 erros + gatilho `/exportar`), parser tolerante a respostas de LLM (`lexicage_sync_v1`), pré-visualização *dry-run* revisável com checkboxes, merge conservador (sem rebaixar `MASTERED` e integrando `+1` no Tetris `E51`) e idempotência por `sessionKey`/SHA-256 em `SharedPreferences`, sem nenhuma alteração no schema Room (`v12`).
- **Opção B:** Importar somente lista simples de palavras inéditas (subaproveitaria `UsoPalavra`, `ErroGramatica`, FSRS e Tetris).
- **Opção C:** Gravação automática sem *dry-run* (arriscaria corromper dados locais caso a LLM externa alucinasse campos).

## Decisões
1. **Domínio Isolado `com.example.data.sync` (`0` Migrations Room):**
   - Toda a lógica reside em `ExternalLlmSyncModels.kt`, `ExternalLlmPromptBuilder.kt`, `ExternalLlmSyncParser.kt` e `ExternalLlmSyncManager.kt`.
   - Reutiliza integralmente as tabelas já existentes em `LexiCageDatabase` (`v12`): `documentos`, `lemas`, `variacoes`, `lema_ocorrencias`, `conversas`, `mensagens`, `usos_palavra`, `erros_gramatica` e `vocab_tetris_*`, além de `StudyRhythmRepository`.
2. **Privacidade no Prompt por Padrão:**
   - `ExternalLlmPromptBuilder` injeta apenas o idioma ativo, diretiva pedagógica (se existir), tema opcional e até 10 palavras diárias, 10 difíceis/vencidas e 5 erros recorrentes — nunca API keys ou histórico completo, aplicando `SensitiveDataRedactor.redact(...)` em todo texto montado.
3. **Parser Tolerante + Validação Estrita na Borda:**
   - `ExternalLlmSyncParser` aceita JSON puro ou cercado por texto/Markdown (` ```json `), remove *trailing commas*, sanitiza HTML/controles, impõe limites (`<= 256 KB`, `<= 100` palavras, `<= 50` erros) e normaliza idioma/datas.
4. **Dry-Run Revisável, Merge Conservador & Idempotência:**
   - `ExternalLlmSyncDialog` exibe resumo prévio e checkboxes por item antes da gravação; palavras `MASTERED` (`retentionState >= 3`) nunca são rebaixadas; traduções já preenchidas nunca são sobrescritas; chaves importadas (`sessionKey` e `contentHash`) ficam registradas em `SharedPreferences` (máx. 200) para bloquear reimportação acidental duplicada.
5. **Descoberta Dual na UI (`G1`):**
   - Acessível tanto pelo modal `+ Conteúdo` (`AddContentSheetDialog`) quanto por `Configurações > Dados` (`DataSettingsSummaryCard`).

## Consequências e Plano de Reversão
- **Positivas:** O usuário estuda em qualquer LLM externa e oficializa o avanço no LexiCage AI em segundos, mantendo 100% da integridade FSRS/Tetris/LGPD e `0` migrations Room.
- **Reversão:** Como o schema Room `v12` não é alterado, o rollback é imediato via `git checkout e51-fechada` (dados já importados permanecem documentos/conversas/lemas padrão compatíveis com `v12`, identificados por `tipoOrigem = "EXTERNAL_LLM"` / `mode = "EXTERNAL_SYNC"`).
