# ADR-0063: Roleplay Socrático — contrato funcional e integração com o chat

- **Status:** Aceita (Fase 6 / §6 do relatório 2026-12-12)

## Contexto
- id: `PluginRegistry.PLUGIN_SOCRATIC_CAGE` (`"study_socratic_cage"`), workspace: `ui/screens/plugins/SocraticCageRoleplayWorkspace.kt`.
- O catálogo prometia cobertura "85%+" (não medida) e declarava `AUDIO_MIC`.
- O código (CONFIRMADO):
  - Cenários por idioma (`LanguageCatalog.socraticScenariosFor`, fallback genérico, `SocraticCageRoleplayWorkspace.kt:89-114`); até 30 lemas permitidos (`:127-129`).
  - Resposta via `llmManager.generateFreeformPrompt` com fallback local `buildLocalSocraticReply` (`:281-321`); TTS por turno (`:206-219`).
  - Registra avanço de retenção via `bridge.onAdvanceRetention` (FSRS GOOD, PL1) quando o aluno usa um lema (`:305-306`).
  - **Não usa microfone**; não mede cobertura lexical.

## Decisão
- Objetivo: usar as palavras-alvo em diálogo situacional.
- Remover `AUDIO_MIC` e declarar `AUDIO_PLAYBACK`.
- Aceitar `PluginLaunchContext`: `topicHint` cria/seleciona cenário; `recentWords` têm prioridade nos lemas-alvo.
- Medir e exibir cobertura = lemas-alvo usados / lemas-alvo da sessão.
- LLM: sim (Fase 1 livre, on-device ok), com fallback local.
- Estados: sem idioma, pensando, erro (fallback local com aviso), sucesso.
- Fora de escopo: entrada por voz.

## Requisitos
| RF | Descrição | Teste de aceite |
|---|---|---|
| RF-235 | Exibir cobertura de palavras-alvo usadas e aceitar tema/palavras vindos do chat | `socratic_cage_input`, `button_socratic_send` |

## Consequências
- `descriptionPt`: "Diálogo situacional guiado por IA (com fallback offline) que prioriza seus lemas em estudo, exibe a cobertura atingida na sessão e registra revisão FSRS quando você usa palavras-alvo."