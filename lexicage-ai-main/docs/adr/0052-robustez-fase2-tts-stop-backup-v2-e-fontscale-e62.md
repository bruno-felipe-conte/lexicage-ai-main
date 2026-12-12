# ADR-0052 — Robustez Fase 2, `OnlineTtsEngine.stop()`, Backup v2 e Validação `fontScale = 200%` (`E62`)

- **Data:** 06/12/2026
- **Status:** Aceita (`/auto-process RECOMENDADAS`)
- **Base:** `e61-fechada` (`f5c54c8`, `Room v17`)
- **Requisitos:** `RF-201..RF-204`, `RNF-64`

## Contexto e Motivação
Após o fechamento das ondas `E59`, `E60` e `E61`, restam quatro lacunas operacionais de confiabilidade, restauração de dados e higiene técnica:
1. Falhas ou truncamentos no JSON da Fase 2 pedagógica ainda não disparam reparo determinístico antes do fallback nem exibem aviso claro com botão de nova tentativa na mensagem e no estado do ViewModel (`RF-201`).
2. `OnlineTtsEngine.stop()` é um `no-op` (`Unit`), deixando chamadas `OkHttp` em voo consumindo socket e thread quando o usuário interrompe ou troca a fala (`RF-202`).
3. `LocalBackupManager` exporta apenas `lexicage_local_backup_v1`, deixando de fora o progresso e tabuleiros do Tetris (`vocab_tetris_boards`, `vocab_tetris_word_progress`) e o cache permanente `word_card_cache` (`v17`) criado na `E60` (`RF-203`).
4. Persistem artefatos legados sem uso ativo: a preferência/parâmetro `server_url`/`serverUrl` com default `http://10.0.2.2:8000` em `VocabularyRepository`/`MainActivity`/`AjustesScreen`/`I18n` e o arquivo órfão `app/libs/lexicage-classes.jar.bak` (`RF-204`).
5. É necessário validar acessibilidade com `fontScale = 2.0f` (`200%`) nas superfícies principais e compilar `:app:assembleRelease` com R8 (`RNF-64`).

## Decisões
1. **`RF-201` (Fase 2 Resiliente):**
   - `TutorTurnParser.repairJsonObject(raw)` aplica higienização linear (sem backtracking exponencial) de `<think>`, cercas markdown, comentários `//` fora de string, trailing commas antes de `}`/`]` e fechamento balanceado de strings/estruturas truncadas.
   - `TutorTurnParser.parse` e `LLMManager` (`runPedagogicalAnalysisPhase2` e `mergePhaseTwoAnalysis`) tentam reparar JSON inválido antes de falhar, preservando integralmente todos os invariantes de provedores, `maxTokens >= 2048` e `FallbackChain`.
   - `ChatRepository` expõe `phase2FailureNotice: StateFlow<String?>`, reporta no `AppErrorReporter`, propaga para `BaseViewModel._lastFallbackNotice` e marca `"PENDING"` durante nova tentativa (`analyzeMessageOnDemand`). `ConversaScreen` exibe `chat_analysis_failed_notice_<id>` + botão `"Tentar análise"` (`>= 48.dp`, `chat_analyze_on_demand_<id>`).
2. **`RF-202` (Cancelamento Real `OnlineTtsEngine.stop()`):**
   - `OnlineTtsEngine` rastreia chamadas ativas em `inFlightCalls` (`ConcurrentHashMap.newKeySet<Call>()`) e acopla cancelamento de coroutine via `invokeOnCompletion`; `stop()` e `release()` cancelam todas as chamadas em voo imediatamente e propagam `CancellationException` sem poluir `AppErrorReporter` com falso erro de rede.
3. **`RF-203` (Backup v2 Retrocompatível):**
   - `LocalBackupManager` evolui para `BACKUP_FORMAT_V2 = "lexicage_local_backup_v2"` (`schemaVersion = 17`), exportando também `vocabTetrisBoards`, `vocabTetrisWordProgress` e `wordCardCache` (`v17`), e aceitando tanto `BACKUP_FORMAT_V1` quanto `BACKUP_FORMAT_V2` no `importBackupJsonMerge` com merge estritamente conservador (maior progresso no Tetris e preservação de cards locais não vazios).
4. **`RF-204` & `RNF-64` (Higiene Legada + `fontScale = 2.0f` + Release R8):**
   - Remoção definitiva de `app/libs/lexicage-classes.jar.bak` e de `server_url`/`serverUrl`/`onUpdateServerUrl` no código de produção e testes.
   - Criação da suíte `E62RobustnessBackupAndFontScaleTest` validando os 4 requisitos + renderização em `fontScale = 2.0f` (`ConversaScreen`, `AjustesScreen`, `WordDropPopover`) + execução completa e `:app:assembleRelease`.

## Consequências e Reversão
- Zero migrations Room (`v17` inalterado).
- Rollback atômico possível via `git checkout e61-fechada`; backups `v1` continuam 100% aceitos após o upgrade para `v2`.
