# ADR-0060: Imitazione — contrato funcional e integração com o chat

- **Status:** Aceita (Fase 6 / §6 do relatório 2026-12-12)

## Contexto
- id: `PluginRegistry.PLUGIN_IMITAZIONE` (`"imitazione"`), workspace: `ui/screens/plugins/ImitazioneShadowingWorkspace.kt`, permissões: `READ_LEXICON`, `AUDIO_PLAYBACK`, `AUDIO_MIC`.
- O catálogo prometia "pontuação de XP graduada".
- O código faz hoje (CONFIRMADO):
  - Exercícios curados (`getSeedImitazioneDrills`); fora do idioma curado mostra `imitazione_empty_state` (`:88-98`).
  - `totalXpEarned` vive só em `remember` (`:103`): **não persiste** entre aberturas.
  - Gravação via `bridge.imitazioneService` (`RECORD_AUDIO`), onda RMS em tempo real (`:328-332`) e avaliação `PhoneticMatchResult` com `score` e `isAcceptable` (`:401-450`).

## Decisão
- Objetivo: treinar pronúncia de frases curadas com feedback imediato.
- XP é **efêmero de sessão** (sem ranking global nesta etapa); "imitação correta" = `PhoneticMatchResult.isAcceptable`.
- Entradas: acervo curado; LLM: não. Saídas: evento de pronúncia avaliada; sem escrita no Room.
- Estados: sem idioma, sem acervo, sem permissão de microfone, gravando, avaliado.
- Fora de escopo: persistir XP, ranking.

## Requisitos
| RF | Descrição | Teste de aceite |
|---|---|---|
| RF-232 | Avaliar a pronúncia gravada e exibir pontuação 0–100% com IPA | `btn_imitazione_record_voice`, `imitazione_shadowing_workspace` |

## Consequências
- `descriptionPt`: "Treino fonético ativo com frases curadas em italiano, áudio de referência, gravação por reconhecimento de voz, pontuação de correspondência (0–100%), IPA e XP por sessão."