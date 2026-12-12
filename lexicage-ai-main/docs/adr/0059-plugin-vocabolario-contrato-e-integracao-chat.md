# ADR-0059: Vocabolario — contrato funcional e integração com o chat

- **Status:** Aceita (Fase 6 / §6 do relatório 2026-12-12)

## Contexto
- id: `PluginRegistry.PLUGIN_VOCABOLARIO` (`"vocabolario"`), workspace: `ui/screens/plugins/VocabolarioExplorerWorkspace.kt`, permissões: `READ_LEXICON`, `AUDIO_PLAYBACK`.
- O catálogo prometia "dicionário de alta densidade com expansão progressiva".
- O código faz hoje (CONFIRMADO):
  - Opera sobre `bridge.lemmasState`, `favoritesSetState` e `difficultSetState` (`VocabolarioExplorerWorkspace.kt:98-100`).
  - Busca bidirecional com debounce de 300 ms em lema, tradução e IPA (`:109-119`, `:248-254`).
  - Filtros por Templo, Favoritos e Difíceis (`:255-259`); auto-teste ocultando PT/alvo (`btn_vocab_ocultar_pt`/`btn_vocab_ocultar_it`, `:308-380`).
  - Gaveta Pareto 80/20 (`Tier.ESSENTIAL` x `Tier.NICHE`, `:387-417`) e nível lexical por `retentionState >= 3` (`:134-139`).
  - Estado vazio com colar texto e documento de amostra (`:152-238`). Não usa LLM.

## Decisão
- Objetivo: consultar e auto-testar o vocabulário já capturado, fechando o ciclo ler → conversar → revisar.
- Entradas: lemas do idioma ativo; `PluginLaunchContext.recentWords` (palavras do chat) devem poder destacar/filtrar a lista. LLM: não.
- Saídas: eventos `LexiCoreBridge` de ingestão/extração; sem escrita direta no Room além da ingestão; SRS sempre via FSRS (PL1).
- Estados: vazio (sem idioma/lemas), sucesso. Acessibilidade: `contentDescription` nos ícones clicáveis.
- Fora de escopo: dicionário externo, gramática detalhada.

## Requisitos
| RF | Descrição | Teste de aceite |
|---|---|---|
| RF-231 | O Explorador filtra por busca, nível, favoritos e difíceis e permite auto-teste | `btn_vocab_ocultar_pt`, `btn_vocab_ocultar_it`, `vocabolario_explorer_workspace` |

## Consequências
- `descriptionPt` do catálogo: "Explorador lexical do vocabulário extraído dos seus textos: busca bidirecional, filtros por nível/favoritos/difíceis, distribuição Pareto 80/20 e auto-teste ocultando termo ou tradução."