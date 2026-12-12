# ADR 0048: Etapa E57 — Isolamento de Idiomas, Room v16, Lembrete Único e Qualidade P1

- **Data:** 2026-12-05
- **Status:** Aceito (`/auto-process` — Fase P)
- **Base:** `e56-fechada` (`d2bd3c7`, Room `v15`)
- **Escopo:** Ondas de correção dos 31 achados `P1` (`AUD-18..AUD-48`) da Auditoria Completa 360°, divididos em 3 fatias verificáveis.

## Contexto e Decisões

1. **Consolidação do Lembrete Diário (`Q2:a` / `AUD-22`):**
   - `DailyReviewReminderWorker` (`com.example.core.study`) torna-se o agendador e executor único do lembrete diário por idioma ativo, adicionando `PendingIntent` (deep-link para Flashcards `DUE_REVIEW`), respeito a *Quiet Hours* e silêncio quando `targetLanguage == null` ou `dueCount == 0`.
   - `StudyRhythmRepository.setReminderEnabled` passa a delegar ao `DailyReviewReminderScheduler` e cancelar trabalhos antigos de `DailyStudyReminderWorker`. `DailyStudyReminderWorker` permanece apenas como casca de compatibilidade para não quebrar testes históricos (`StudyRhythmAndReminderE18Test` / `MasterPatternsE43Test`), sem disparar segunda notificação.

2. **Migration Room Aditiva `v15 → v16` (`AUD-38`):**
   - `MIGRATION_15_16` normaliza códigos ISO-2 remanescentes para BCP-47 canônico de todos os idiomas do `LanguageCatalog` (ex.: `it`→`it-IT`, `en`→`en-US`, `ja`→`ja-JP`, `zh`→`zh-CN`, `ru`→`ru-RU`, `nb`→`nb-NO`, `th`→`th-TH`, `es`→`es-ES`, `fr`→`fr-FR`, `de`→`de-DE`, `pt`→`pt-BR`, inclusive variantes com `_`) e cria índices ausentes sem perda de dados (`app/schemas/.../16.json`).

3. **Segurança & Robustez (`AUD-46`, `AUD-39`, `AUD-47`):**
   - `SecretCipher` opera em modo fail-closed em produção sem retornar chave em texto claro silenciosamente.
   - URLs de webhooks e provedores customizados validadas na borda com `HttpUrl` exigindo `https://`.
   - `SensitiveDataRedactor` estende máscara para tokens `hf_*` e `ya29.*`.
   - `proguard-rules.pro` preserva estritamente símbolos JNI (`GgufInferenceEngine`, `GgufTokenCallback`), `ListenableWorker`s e `AppWidgetProvider`, com `isShrinkResources = true`.

## Tabela das 5 Fronteiras (`E57` — Persistência, Agenda e Segurança)

| Fronteira | Análise |
| :--- | :--- |
| **Leitura** | Escrita (`WritingLabViewModel`), `UsoPalavraDao`, `ErroGramaticaDao`, Drawer BCP-47 e Widget filtram estritamente pelo idioma ativo normalizado; SAF limita leitura a `20 MB`. |
| **Tempo** | `epochDay` em fuso local elimina virada antecipada às 21h BRT; `TwoPhaseStreamingE14Test` sincroniza com `CountDownLatch` em vez de relógio; debounce e streaming preservados em IO/Default. |
| **Estado** | `LocalBackupManager` abre SAF em `"wt"` impedindo lixo residual; `Intent` do Widget remove extras após consumo em `MainActivity`; `UserLanguageProfile` e wipe sincronizam todas as tabelas. |
| **Módulo** | `LemaDao`, `ChatDao`, `LanguageDetector`, `DailyReviewReminderWorker`, `LocalBackupManager`, `FallbackChain`, `FSRS`, `PiperOfflineEngine`, `SecretCipher` mantendo fronteiras limpas sem acoplamento cruzado. |
| **Ciclo** | Zero vazamento de `WebView` (`destroy()`), `onTrimMemory` liberando runtime nativo, `MIGRATION_15_16` 100% aditiva e regressão acumulada verde após cada fatia. |
