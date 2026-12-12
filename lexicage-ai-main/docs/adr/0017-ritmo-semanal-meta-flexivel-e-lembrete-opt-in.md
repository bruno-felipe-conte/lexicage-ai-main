# ADR 0017 — Ritmo Semanal Não-Punitivo, Meta Flexível e Lembrete Gentil Opt-in (Onda UX-3)

- **Status:** Aceito e Implementado (Etapa 18 — `e18-fechada`)
- **Data:** 23/11/2026
- **Decisores:** Equipe LexiCage AI

## Contexto

Streaks rígidos diários produzem abandono abrupto após a primeira falha (*what-the-hell effect*), enquanto a ausência completa de feedback de continuidade enfraquece a formação de hábito. Na consultoria de retenção aprovada, optou-se por continuidade gentil baseada em **Ritmo Semanal** (ex.: 4 de 7 dias), meta diária flexível e lembrete opt-in desligado por padrão.

## Decisão

Implementar `StudyRhythmRepository` (sem alterar o schema Room) integrado às ações reais de estudo (`BaseViewModel`), exibir o strip de 7 dias no slot reservado do `DailyJourneyHeroCard` e agendar `DailyStudyReminderWorker` via `WorkManager` somente sob opt-in explícito do usuário, suprimindo a notificação automaticamente se o aluno já estudou no dia.

## Consequências

- **Positivas:** incentiva retorno espontâneo sem ansiedade; respeita a atenção do usuário; zero migrations de banco.
- **Trade-offs:** lembrete periódico via `WorkManager` tem janela aproximada gerenciada pelo SO (adequado para um lembrete gentil e eficiente em bateria).
