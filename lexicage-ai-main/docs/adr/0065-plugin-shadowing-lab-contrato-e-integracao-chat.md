# ADR-0065: Shadowing Lab — contrato funcional e integração com o chat

- **Status:** Aceita (Fase 6 / §6 do relatório 2026-12-12)

## Contexto
- id: `PluginRegistry.PLUGIN_SHADOWING_LAB` (`"study_shadowing_lab"`), workspace: `ui/screens/plugins/ShadowingProsodyLabWorkspace.kt`, permissões incluem `AUDIO_MIC`.
- O catálogo prometia "contorno de onda comparativo". O código (CONFIRMADO):
  - Exercícios curados de pares mínimos/geminação (`LanguageCatalog.shadowingDrillsFor`, `ShadowingProsodyLabWorkspace.kt:70-92`).
  - Áudio de referência via TTS (`button_shadowing_listen_model`), captura via `bridge.imitazioneService` (`SpeechRecognizer`, `button_shadowing_record`) e onda RMS em tempo real (`:206-221`).
  - Feedback com limiar `score >= 80` (`:278-281`). Não há contorno comparativo de pitch nem XP persistido.

## Decisão
- Objetivo: treinar ritmo/geminação com avaliação imediata.
- Depende do TTS híbrido (online/Piper/sistema) e do `SpeechRecognizer`; critério de acerto = `score >= 80`.
- XP: não existe. LLM: não.
- Estados: sem idioma, sem acervo, sem permissão de microfone, gravando, avaliado.
- Fora de escopo: contorno de pitch comparativo.

## Requisitos
| RF | Descrição | Teste de aceite |
|---|---|---|
| RF-237 | Reproduzir modelo, gravar e avaliar a pronúncia do exercício | `button_shadowing_listen_model`, `button_shadowing_record` |

## Consequências
- `descriptionPt`: "Laboratório curado de pares mínimos e geminação em italiano com áudio de referência, onda acústica em tempo real (RMS) e avaliação imediata de pronúncia."