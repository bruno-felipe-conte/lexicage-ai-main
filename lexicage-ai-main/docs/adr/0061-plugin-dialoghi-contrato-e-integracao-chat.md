# ADR-0061: Dialoghi — contrato funcional e integração com o chat

- **Status:** Aceita (Fase 6 / §6 do relatório 2026-12-12)

## Contexto
- id: `PluginRegistry.PLUGIN_DIALOGHI` (`"dialoghi"`), workspace: `ui/screens/plugins/DialoghiContextualWorkspace.kt`, permissões: `READ_LEXICON`, `AUDIO_PLAYBACK`.
- O catálogo falava em "simulações da vida real". O código (CONFIRMADO):
  - 100% template local: `buildScenariosFromLemmas` + `LanguageCatalog.dialogueLinesFor`; **nenhuma chamada LLM** (`DialoghiContextualWorkspace.kt:102-108`).
  - Revelação turno a turno (`revealedTurnsCount`), TTS por fala (`:407-422`), tradução opcional, desafios de múltipla escolha com opções embaralhadas (PL6).

## Decisão
- Objetivo: praticar compreensão de diálogos montados com o vocabulário do aluno.
- Mantém geração instantânea e offline por template; roadmap: geração opcional via LLM com cache local.
- Entradas: lemas; LLM: não. Saídas: XP de sessão; eventos de extração; sem escrita no Room.
- Estados: sem idioma, sem lemas (colar texto/amostra), cenário ativo.
- Fora de escopo: voz do aluno, geração via LLM.

## Requisitos
| RF | Descrição | Teste de aceite |
|---|---|---|
| RF-233 | Montar cenários de diálogo offline a partir dos lemas e permitir responder desafios | `dialoghi_contextual_workspace` |

## Consequências
- `descriptionPt`: "Diálogos situacionais montados offline a partir dos lemas do seu vocabulário, com revelação turno a turno, áudio por fala, tradução opcional e desafios de múltipla escolha."