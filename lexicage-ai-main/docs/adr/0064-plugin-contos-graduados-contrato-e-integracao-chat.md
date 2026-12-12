# ADR-0064: Contos Graduados — contrato funcional e integração com o chat

- **Status:** Aceita (Fase 6 / §6 do relatório 2026-12-12)

## Contexto
- id: `PluginRegistry.PLUGIN_GRADED_STORY` (`"study_graded_story_gen"`), workspace: `ui/screens/plugins/GradedStorytellerWorkspace.kt`.
- O catálogo prometia "lemas mais difíceis da semana". O código (CONFIRMADO):
  - Seleciona 5 lemas por menor `retentionState` (`GradedStorytellerWorkspace.kt:70-72`) — não considera `lapses`.
  - Começa com template local bilíngue (`buildLocalGradedStoryIt/Pt`, `:74-79`).
  - "Gerar Novo Conto" usa `llmManager.generateFreeformPrompt` com JSON `{"target","pt"}`, botão Parar e fallback local (`:142-248`).

## Decisão
- Objetivo: reforçar palavras fracas lendo um microconto.
- Seleção: `recentWords` do contexto (até 5) têm prioridade; sem elas, ordenar por `retentionState` asc, `lapses` desc, `dueAt` asc.
- LLM: sim (3 frases, on-device ok) com fallback offline; custo = 1 chamada curta por conto.
- Estados: gerando, erro (aviso + template local), sucesso.
- Fora de escopo: histórico de contos.

## Requisitos
| RF | Descrição | Teste de aceite |
|---|---|---|
| RF-236 | Gerar conto bilíngue com até 5 palavras pedidas ou de menor retenção | `button_generate_graded_story`, `button_stop_graded_story` |

## Consequências
- `descriptionPt`: "Gera microcontos bilíngues de 3 frases costurando até 5 palavras pedidas no chat ou de menor retenção/maior dificuldade no seu léxico, com áudio e fallback offline."