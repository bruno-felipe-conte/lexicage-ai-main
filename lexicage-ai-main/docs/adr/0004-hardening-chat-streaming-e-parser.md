# ADR 0004 — Hardening do Chat: Streaming Seguro, Contrato de Erro com Retry e Semântica de SRS

- **Data:** 21/11/2026
- **Status:** Aceita
- **Etapa:** E8

## Contexto
A auditoria técnica do módulo de Chat (`ConversaScreen.kt`, `TutorTurnParser.kt`, `ChatRepository.kt`, `BaseViewModel.kt`) identificou:
1. `streamingReply` chegava à tela mas não era renderizado, e precisava respeitar o modo Foco Auditivo para não vazar texto oculto.
2. Em caso de falha de parse ou rede, uma resposta genérica (`"Ciao! Molto bene..."`) era gravada no histórico e reenviada ao LLM como contexto real.
3. O controle do card SRS inline ficava em estado local da UI (`lastReviewedSrsCardId`), com intervalos fixos (`+1d/+3d/+7d`) e sem opção de erro ("Errei").
4. `org.json` já é suportado nativamente no Android e nos testes Robolectric sem dependências adicionais.

## Decisões
1. **Contrato de Erro Recuperável (`ChatTurnError`)**:
   - Em falha de parse ou erro de rede/LLM, a mensagem do usuário permanece no histórico, **nenhuma** resposta sintética da IA é inserida no banco, o cartão SRS pós-turno não é disparado sem veredito, e a UI exibe um card discreto com ação **"Tentar novamente"** que reenvia a última mensagem do usuário.
2. **Semântica de `SrsRating` (com "Errei")**:
   - `AGAIN (0)`: `retentionState = 0`, próxima revisão em 12 horas (`intervalDays = 0`), feedback `"✓ Revisado: +12h"`.
   - `HARD (1)`: `retentionState = 1`, próxima revisão em 1 dia (`intervalDays = 1`).
   - `GOOD (2)`: `retentionState = (atual + 1).coerceAtMost(3)`, próxima revisão em 3 dias (`intervalDays = 3`).
   - `EASY (3)`: `retentionState = (atual + 2).coerceAtMost(3)`, próxima revisão em 7 dias (`intervalDays = 7`).
   - Dados persistidos existentes (`retentionState` em `0..3`) permanecem 100% compatíveis.
3. **Migração Retrocompatível de `ChatMessage`**:
   - `mainTip` e `replyTranslation` passam a `String?`. Em `MensagemEntity.toChatMessage()`, valores legados `""` são convertidos para `null` sem alteração destrutiva no schema Room.
4. **Manutenção de `org.json` na E8**:
   - Endurecer `TutorTurnParser` mantendo `org.json` e testes via Robolectric. A migração para `kotlinx.serialization` + JSON Schema enforcement nos providers será tratada em onda dedicada futura.

## Consequências
- **Positivas:** Histórico limpo para o LLM, controle SRS consistente com FSRS/retenção, zero regressão de banco legado e foco total em estabilidade nesta etapa.
- **Trade-offs:** O parser mantém fallbacks para sinônimos até a onda futura de Structured Output.
