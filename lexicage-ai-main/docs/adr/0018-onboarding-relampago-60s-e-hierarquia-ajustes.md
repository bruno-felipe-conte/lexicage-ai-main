# ADR 0018 — Onboarding Relâmpago Inline (60s) e Classificação Preferências vs. Avançado em Ajustes (Onda UX-4)

- **Status:** Aceito e Implementado (Etapa 19 — `e19-fechada`)
- **Data:** 23/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

Novos usuários que abrem o app sem documentos ainda encontravam um estado vazio genérico, enquanto usuários que visitam `Ajustes` viam configurações técnicas (chaves de API, Ollama, servidor local) misturadas visualmente com preferências cotidianas (Idioma, Aparência, Ritmo/Retenção).

## Decisão

1. Implementar `QuickStartOnboardingCard` **inline** no estado vazio do `LexicoScreen` (não-bloqueante, preservando navegação livre e todos os `testTag`s/textos dos testes E2E), levando o aluno ao 1º texto e ao 1º turno com o Tutor IA em ≤ 60 segundos.
2. Adicionar classificação clara `AjustesTabTier` (*Preferências do Aluno* vs. *Avançado — IA & Rede*) em `AjustesScreen` sem quebrar nenhum controle ou `testTag` existente.

## Consequências

- **Positivas:** redução de atrito no Dia 0; menor intimidação técnica em Ajustes; 100% retrocompatível com a suíte E2E.
- **Trade-offs:** o onboarding inline desaparece automaticamente assim que o primeiro documento é carregado, cedendo lugar ao `DailyJourneyHeroCard` (E16 + E18).
