# ADR 0047 — E56: Estabilidade Crítica P0 (Áudio, Backup Merge-Only, FTS4, JNI & Segurança)

- **Status:** Aceito (Modo `/auto-process` — `E56`)
- **Data:** 2026-12-04
- **Contexto:** A Auditoria Completa 360° pós-`E55` identificou 17 achados `P0` que afetavam integridade de dados (cascata destrutiva em `REPLACE` durante restore/sync e corrupção do índice `mensagens_fts`), reprodução de áudio offline (corte imediato de PCM no `finally`, sobreposição de `SystemTtsEngine` no prefetch e race em `AudioTrack`/`MediaPlayer`), segurança JNI GGUF (Use-After-Free entre `nativeGenerateStream` e `nativeFreeModel`), isolamento de idioma na troca em Ajustes, UI/ANR (PDFBox na Main Thread e `Theme.kt` forçando esquema escuro em temas claros), plugins (`Imitazione` `/ by zero` e serviço de fala simulado) e segurança em release (`BuildConfig.GEMINI_API_KEY` + `allowBackup`).

## Decisões Arquiteturais

1. **Ciclo de Vida JNI GGUF:** `cancel_requested` só pode ser reiniciado dentro de `instance->mtx`, e `nativeFreeModel` deve sinalizar cancelamento e adquirir `instance->mtx` antes de `delete instance`, complementado por espera cooperativa no `GgufInferenceEngine`.
2. **Áudio Multi-Camada Assíncrono:** `SystemTtsEngine` expõe `prepareUtterance()` para adiamento seguro até o `consumer` do `UnifiedAudioPlayer`; `AndroidAudioPlaybackAdapter` passa a gerenciar `MediaPlayer` e `AudioTrack` com `AtomicReference`, streaming PCM em blocos com espera por `playbackHeadPosition` e `release()` exclusivo no `finally` de `playRawPcm`. No servidor Python (`server.py`), `proxy_tts` deixa de ser `async def` bloqueante e usa threadpool do Starlette com `_PIPER_SEMAPHORE`.
3. **Room Merge-Only & FTS4 Sem Cascata Cega:** `LocalBackupManager` e `ExternalLlmSyncManager` executam dentro de `db.withTransaction`, utilizando `insertIgnore` + `UPDATE` explícito em vez de `REPLACE` (que disparava `ON DELETE CASCADE` em `Variacao`, `Flashcard`, `LemaOcorrencia`, `mensagens` e `erros_gramatica`). Excluir conversas em `ConversaDao`/`ChatRepository` apaga `mensagens` explicitamente dentro de `@Transaction` para disparar `BEFORE DELETE` de `mensagens_fts`.
4. **Segurança & UI:** `android:allowBackup="false"` (backup explícito via SAF `LocalBackupManager`), `LexiDueCardsWidgetProvider` com `android:exported="true"`, `BuildConfig.GEMINI_API_KEY` restrito a `BuildConfig.DEBUG`, `Theme.kt` obedecendo exclusivamente `themeConfig.isDark`, e leitura/PDFBox executados em `Dispatchers.IO`.

## Tabela das 5 Fronteiras (`E56`)

| Fronteira | Regra Aplicada |
|---|---|
| **Leitura** | Leitura de URI/PDFBox/JSON movida para `Dispatchers.IO`; restore SAF usa `insertIgnore` + `UPDATE` sem apagar filhos. |
| **Tempo** | `playRawPcm` aguarda `playbackHeadPosition`; `GgufInferenceEngine.close()` aguarda geração cancelada; `proxy_tts` não bloqueia loop asyncio. |
| **Estado** | `selectActiveStudyLanguage` preserva `targetLanguage` da conversa anterior; `returnToFlashcard(cardId)` propaga `initialCardId`; badge ortográfico `"Quase"` permanece no verso. |
| **Módulo** | Alterações localizadas em `core/tts`, `data/backup`, `data/sync`, `data/local`, `data/llm` + `cpp`, `ui/` e `server.py`. |
| **Ciclo** | Zero alterações de schema Room (permanece `v15`); `E56CriticalP0FixesTest` + `test_server_tts.py` validam todos os `P0`s antes da tag `e56-fechada`. |

## Delta STRIDE (`E56`)

- **Information Disclosure (`BuildConfig` / Auto Backup):** Mitigado restringindo `BuildConfig.GEMINI_API_KEY` a `DEBUG` e definindo `android:allowBackup="false"`.
- **Denial of Service (`server.py` / Main Thread / JNI UAF):** Mitigado com endpoint `proxy_tts` em threadpool + semáforo Piper, PDFBox em `Dispatchers.IO` e mutex lifecycle no JNI C++.
- **Tampering / Data Loss (Room `REPLACE` / FTS4):** Mitigado com `withTransaction`, `UPDATE` em lugar de `REPLACE` e exclusão explícita de `mensagens` antes de `conversas`.
