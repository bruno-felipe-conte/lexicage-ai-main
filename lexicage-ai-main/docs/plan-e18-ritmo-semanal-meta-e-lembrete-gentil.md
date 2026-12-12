# Plano de Engenharia — Etapa 18 (E18 / Onda UX-3): Ritmo Semanal, Meta Diária Flexível & Lembrete Gentil Opt-in

> **Etapa:** E18 · **Fase:** P (`/plan`) · **Data:** 23/11/2026  
> **Pré-requisito:** Etapa 17 fechada (`e17-fechada`)  
> **ADR Vinculado:** [ADR 0017](adr/0017-ritmo-semanal-meta-flexivel-e-lembrete-opt-in.md)  
> **Status:** ⏳ Aguardando aprovação explícita (`"aprovado"`) antes de qualquer código (`/build`).

---

## 1. Problema & Objetivo (Onda UX-3 da Consultoria)

O app já possui o **Percurso Inteligente (`E16`)** e a ponte **FSRS → Conversa (`E17`)**, mas ainda não oferece:
1. **Continuidade gentil (sem streak punitivo):** um indicador visual calmo de **Ritmo Semanal** (ex.: `3 de 4 dias esta semana`) que celebra consistência real sem punir um dia perdido.
2. **Meta diária configurável:** `Leve (3 palavras)`, `Equilibrada (5 palavras)` ⭐ ou `Imersiva (10 palavras)`.
3. **Lembrete diário opt-in silencioso:** desligado por padrão, agendado via `WorkManager` (`PeriodicWorkRequest` de 24h) apenas quando o usuário ativar explicitamente nos Ajustes e disparando notificação suave somente se o aluno ainda não estudou hoje.

---

## 2. Arquitetura & Fluxo

```mermaid
flowchart LR
    ACTIONS["Ações Reais de Estudo\n(Mensagem no Chat / Revisão SRS / Captura)"]
    REPO["StudyRhythmRepository\n(SharedPreferences + StateFlow @Immutable)"]
    HERO["DailyJourneyHeroCard (Slot E16)\nStrip de Ritmo Semanal (Seg..Dom)"]
    AJUSTES["AjustesScreen\nMeta Diária + Switch Lembrete Opt-in"]
    WORKER["DailyStudyReminderWorker\n(WorkManager 24h · opt-in · silencioso)"]

    ACTIONS -->|"recordStudyActivity(date)"| REPO
    REPO --> HERO
    REPO --> AJUSTES
    AJUSTES -->|"toggleReminder(enabled, hour)"| WORKER
    WORKER -.->|"só notifica se não estudou hoje"| REPO
```

### Contratos & Regras de Design (`AGENTS.md`)
- **Zero migrations Room:** persistência leve e atômica em `SharedPreferences` (`lexicage_study_rhythm_prefs`) via `StudyRhythmRepository` (datas em formato ISO `YYYY-MM-DD`, janela deslizante dos últimos 7 dias + `weeklyGoalDays` default `4`, `dailyWordGoal` default `5`, `reminderEnabled` default `false`, `reminderHour` default `20`).
- **Estabilidade Compose:** `StudyRhythmSnapshot` anotado com `@Immutable`.
- **Slot preenchido:** o indicador de **Ritmo Semanal** (`testTag("weekly_rhythm_strip")`) encaixa no slot reservado no `DailyJourneyHeroCard` da E16 (usando exclusivamente `theme.colors.*`, `LocalLexiTokens.current` e `heightIn(min = 48.dp)` nos controles).
- **Segurança & Privacidade (STRIDE):** nenhum conteúdo pessoal do aluno entra na notificação local (apenas texto neutro em `PT`/`IT`); permissão `POST_NOTIFICATIONS` já declarada no `AndroidManifest.xml` (E15) e checada com segurança antes de postar notificação.

---

## 3. Requisitos & Matriz de Rastreabilidade

| ID | Requisito | Critério de Aceite Verificável | Teste Alvo |
| :--- | :--- | :--- | :--- |
| **RF-29** | `StudyRhythmRepository` com ritmo semanal não-punitivo e meta flexível | Registrar atividade em 2 dias distintos marca `daysStudiedThisWeek == 2` sem zerar quando há um dia vazio no meio; persiste `dailyWordGoal` (`3/5/10`), `weeklyGoalDays` (`3..7`) e `reminderEnabled` (default `false`). | `StudyRhythmAndReminderE18Test` |
| **RF-30** | Strip de Ritmo Semanal no `DailyJourneyHeroCard` + controles em `AjustesScreen` | `weekly_rhythm_strip` exibido no Card Hero; controles de meta diária e switch `switch_daily_reminder_enabled` (`≥ 48dp`) em `AjustesScreen`. | `StudyRhythmAndReminderE18Test` + `check_design.sh` |
| **RF-31** | `DailyStudyReminderWorker` opt-in que não incomoda quem já estudou hoje | Worker retorna `Result.success()` **sem** postar notificação quando `reminderEnabled == false` ou quando `studiedToday == true`; respeita `cancel()` ao desligar. | `StudyRhythmAndReminderE18Test` |

---

## 4. Decomposição em Tarefas (≤ 1 commit cada)

1. **T1 — `StudyRhythmRepository.kt`:** snapshot `@Immutable`, registro de atividade diária (`recordStudyActivity`), cálculo de janela de 7 dias e persistência de meta diária + lembrete opt-in.
2. **T2 — `DailyStudyReminderWorker.kt`:** `CoroutineWorker` de lembrete gentil (opt-in, `ExistingPeriodicWorkPolicy.UPDATE`, checagem de `studiedToday` + `POST_NOTIFICATIONS`, sem spam).
3. **T3 — Integração UI (`BaseViewModel.kt`, `MainActivity.kt`, `LexicoScreen.kt`, `AjustesScreen.kt`):** registrar estudo ao enviar mensagem no Chat ou confirmar revisão SRS; exibir `weekly_rhythm_strip` no `DailyJourneyHeroCard`; expor seletor de meta diária + `switch_daily_reminder_enabled` na aba `Dados & Retenção` de `AjustesScreen`.
4. **T4 — Testes `StudyRhythmAndReminderE18Test.kt` + `/check`:** testes de ritmo não-punitivo, persistência, Worker com `TestListenableWorkerBuilder`, `scripts/check_design.sh` e regressão E16–E17 (sem compilar APK).
