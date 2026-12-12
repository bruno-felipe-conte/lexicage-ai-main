# Changelog — LexiCage AI

Todas as alterações notáveis deste projeto são documentadas neste arquivo, seguindo o padrão [Keep a Changelog](https://keepachangelog.com/pt-BR/1.0.0/) e [Semantic Versioning](https://semver.org/lang/pt-BR/).

---

## [2.8.0] — 2026-12-07 (Etapas 56–65 — Estabilidade P0/P1, Room v17, Balão-Gota PT-BR, Ajustes 6 Categorias, Backup v2, OpenRouter/GGUF, Tetris Contínuo & Anexos Exclusivos por Chat)

### Adicionado & Alterado
- **Conteúdo Exclusivo por Chat, Anexos Múltiplos N:N & Guarda de Idioma (`E65` — `e65-fechada`, `f517268`, ADR 0055, `RF-220..RF-225`, `RNF-69..RNF-70`):**
  - Remoção do fluxo global de importação de conteúdo no Léxico (`LexicoScreen`), mantendo a entrada de documentos e texto colado exclusivamente no chat.
  - `AddContentSheetDialog` corrigido (callback antes do `dismiss`), reuso de documentos já importados no próprio chat e ocultação de LLM Externa no modal do chat.
  - Suporte a anexos múltiplos N:N por conversa com RAG multi-documento (`DocumentContextRetriever.retrieveMultiple`).
  - CTA dedicado em chat vazio, badge de contagem no compositor, strip de anexos por sessão com desvinculação e guarda de idioma (`BaseViewModel.resolveActiveChatLanguage`) que evita extração indevida para o Léxico global em mismatch de idioma.
- **Sanitização GGUF Local, Fallback HTTP 200 Vazio & Tetris Contínuo (`E64` — `e64-fechada`, `0a6a56d`):**
  - Sanitização de saída em modelos GGUF locais (`llama.cpp`), fallback quando resposta HTTP 200 retorna corpo vazio e fluxo de peças contínuas no Vocab Tetris.
- **Ranking OpenRouter/OpenCode, Resiliência JSON no Chat & Bateria Exaustiva (`E63` — `e63-fechada`, `e87dae4`):**
  - Ranking inteligente para OpenRouter/OpenCode, resiliência aprimorada de parsing JSON no chat e ampliação da bateria de testes de conversa.
- **Robustez Fase 2, OnlineTts.stop Real, Backup v2 & fontScale 200% (`E62` — `e62-fechada`, `ef57ec1`):**
  - Reparo JSON de Fase 2 com aviso explícito ao usuário, parada real no `OnlineTts.stop`, Backup SAF v2 contemplando Vocab Tetris e `WordCard` (`Room v17`), higiene de código legado e suporte a `fontScale = 200%`.
- **Balão-Gota de Tradução PT-BR & Ajustes em 6 Categorias (`E60` + `E61` — `e60-fechada` / `e61-fechada`, `f5c54c8`):**
  - Balão-Gota de tradução PT-BR com migration aditiva `Room v16 → v17` (`17.json`), `AjustesScreen` organizado em 6 categorias, Drawer compacto, autodetecção de provedor/idioma de IA e higiene de idiomas.
- **Higiene Imediata, Conversa Desempilhada & Tetris Mini-Sheet Acessível (`E59` — `e59-fechada`, `603f4ba`):**
  - Desempilhamento visual da tela de Conversa e mini-sheet acessível do Vocab Tetris.
- **Mapa de Conexões, Widget Night & Higiene Gradle (`E58` — `e58-fechada`, `540346b`):**
  - Introdução da governança de dependências/conexões (`docs/MAPA.md`, `docs/mapa.json`, `scripts/verificar-mapa.js`), tema escuro (`values-night`) no Widget e higiene Gradle (`AUD-49..AUD-57`).
- **Isolamento BCP-47, Room v16, Lembrete Único & Regras R8 (`E57` — `e57-fechada`, `a3b62b4`):**
  - Isolamento estrito BCP-47, migration aditiva `Room v15 → v16` (`16.json`), lembrete único de estudo, ajustes em IA/Voz/FSRS e regras R8 (`AUD-18..AUD-48`).
- **Correção de 17 P0s Críticos de Auditoria (`E56` — `e56-fechada`, `d2bd3c7`):**
  - Correções críticas cobrindo isolamento de idioma, JNI/nativo, FSRS, áudio/TTS, backup, FTS4 e segurança.

### Pré-Voo & Verificação (`v2.8.0`)
- `python3 -m unittest scripts/test_server_tts.py -v`: **`17/17` OK** (`0.053s`).
- `bash scripts/check_design.sh`: **`Violações atuais: 0 (baseline: 0)`**.
- `node scripts/verificar-mapa.js`: **`OK: 46 nós e 59 conexões verificadas em docs/MAPA.md e docs/mapa.json.`**.
- `:app:testDebugUnitTest` (na tag base `e65-fechada`): **`105` suítes, `494/494` testes aprovados** (`0` falhas, `0` erros, `0` pulados).
- `:app:assembleDebug` + `:app:assembleRelease` (WSL2 JDK 17): `BUILD SUCCESSFUL` com `lintVitalRelease` limpo e R8 ativo (`app-debug.apk`: `115.480.168` bytes; `app-release-unsigned.apk`: `89.666.870` bytes), `BuildConfig.GEMINI_API_KEY = ""`, e auditoria DEX **`APK_SECRET_HITS=0`** (`SCANNED_FILES=207`).

---

## [2.7.0] — 2026-12-04 (Etapas 49–55 — pt-BR Nativo Fixo, Evolução FSRS/Chat P0–P2, Shadowing, FTS4, Widget, Piper .tar.bz2 & Simplificação Editorial E55)

### Adicionado & Alterado
- **Simplificação Editorial, Títulos Humanos & Fluxo de Conversa (`E55` — `e55-fechada`, `RF-160..RF-165`, `RNF-51`):**
  - Remoção do botão redundante `+ Conteúdo` na `LexiTopBar` (`TopBarMode.FULL`), mantendo a importação via onboarding do Léxico, Drawer e `+` do chat.
  - Remoção do controle segmentado redundante `Catálogo | Instalados` em `PluginStoreScreen` (mantendo a barra horizontal única, título `"Recursos extras"` e badge `"N • M ativos"`).
  - Simplificação da aba Escrita (`WritingLabScreen`): gaveta recolhida `"Meu Progresso"`, bloco compacto `"Recite o texto"` com ícone de microfone (`>= 48dp`), pop-up informativo periódico (`1x/dia` com `"Não ver mais"` persistido em `UiPreferencesRepository`) e títulos humanos em vez de jargão técnico na UI principal (`"Progresso do Vocabulário"`, `"Evolução Diária"`, `"Domínio das Palavras"`, `"Lista de Palavras"`, `"No aparelho"`).
  - Importação acionada pelo `+` do compositor no chat agora anexa o documento diretamente à conversa ativa (`BaseViewModel.armAttachNextImportToActiveConversa`), preservando a sequência do Tetris por idioma.
- **Arquitetura de Idiomas Unificada (`E49` / `e49.1` / `E53` / `E54` — ADRs 0043 e 0044):**
  - **Idioma nativo `pt-BR` fixo (`NativeLanguage`) & `targetLanguage: String? = null` (`StudyLanguageSettings`):** zero idioma implícito na instalação limpa; `LanguageCatalog` unificado (11 idiomas prontos + perfis BCP-47 customizados via `UserLanguageProfileRepository`); remoção integral de `AppLanguage.IT`/`itStrings`, empty states editoriais quando sem idioma-alvo, 100% dos prompts parametrizados e guarda `NoHardcodedLanguageLiteralTest` com allowlist zerada (`bur14ParallelAllowlist = emptySet()`).
  - **Configurações em Categorias & WordCards / Tetris / Ponte LLM (`E49`–`E52`):** `AjustesScreen` em 6 categorias, `WritingLabScreen` exclusiva, `WordCardEnrichmentService` + tabela de conjugação (`Room v11`), `VocabTetris` estilo Game Boy (`Room v12`) e `ExternalLlmSyncManager` (`lexicage_sync_v1`).
- **Flashcards & Chat P0 → P1 (`E50` — `e50-p1-fechada`, Room `v14`, ADR 0045):**
  - Correção do filtro Real `"Revisão Devida"` (`dueAt <= now`), `FSRS.previewIntervals`, `SrsRatingBar` unificado (Flashcards, `QuickReviewBanner` e Chat) e `TtsPlayButton`.
  - Desfazer avaliação FSRS com log granular (`flashcard_review_logs`), limites/meta/streak diários + resumo de sessão, Modo Misto adaptativo + *bury siblings*, `"Quase"` em ortografia, menu `⋯` (suspender/enterrar/`"já sei"`/editar), recuperação *Leech* (`lapses >= 8`), `desiredRetention` configurável + heatmap/previsão 7d, lembrete diário WorkManager (`POST_NOTIFICATIONS`), cards de correção no Chat, resumo pós-sessão (`>= 3` turnos), alvos do dia, `ContextPackBuilder` pedagógico, modos `Livre`/`Debate`/`Roleplay`, balão enxuto, `"Como responder?"` (`<= A2`) e ponte `"Sessão do dia"`.
- **Evolução P2 (`E51` — `e51-p2-fechada`, Room `v15`, ADR 0046):**
  - **Shadowing Genérico (`D1`):** `ShadowingEvaluator` (alinhamento DP, WER e destaque palavra a palavra) + `ShadowingPracticeDialog` no Chat e nos Flashcards.
  - **Busca Full-Text `@Fts4` & Favoritos (`D2`):** `MensagemFts` (`mensagens_fts`), `MIGRATION_14_15`, `FtsQuerySanitizer` e filtro `"Favoritos"` no `LexiNavigationDrawer` isolado por `targetLanguage`.
  - **CSV RFC-4180 & Backup SAF Merge-Only (`D3`):** `VocabularyCsvCodec` + `LocalBackupManager` via Android SAF sem perda de dados; `.apkg` formalmente adiado no ADR 0046.
  - **Widget `"N cards vencidos"` (`D4`) & SPIKE FSRS (`D5`):** `LexiDueCardsWidgetProvider` (`AppWidgetProvider` + `RemoteViews`) com deep-link direto em `"Revisão Devida"`, e SPIKE ADR 0046 mantendo pesos padrão FSRS-4.5.
- **Motor Nativo, Piper & Kit Oracle Cloud (`E54` — `e54-fechada`, ADR 0039):**
  - Suporte a extração segura `.tar.bz2` (com proteção Zip-Slip via `commons-compress`), retomada HTTP 206 (`PiperModelDownloadWorker` + `enqueueForTargetLanguage` via `PiperVoiceResolver`), otimização `-O3` + `armv8-a` seguro (`BUR-15`, evitando `SIGILL` em ARMv8.0/8.1), remoção dos 5 symlinks `spm-headers` e kit `deploy/oracle/` + `server.py`.

### Pré-Voo & Verificação (`v2.7.0`)
- `python3 -m unittest scripts/test_server_tts.py -v`: **`14/14` OK**.
- `scripts/check_design.sh`: **`0` violações** (`baseline: 0`).
- `:app:testDebugUnitTest --rerun` (WSL2 JDK 17): **`90` suítes, `422/422` testes aprovados** (`0` falhas, `0` erros, `0` pulados).
- `:app:assembleDebug` + `:app:assembleRelease`: `lintVitalRelease` limpo + R8 ativo (`app-debug.apk`: `115.629.015` bytes; `app-release-unsigned.apk`: `90.146.101` bytes) + auditoria DEX **`APK_SECRET_HITS=0`**.

---

## [2.6.0] — 2026-11-30 (Etapa 48 — Composer Estilo Antigravity IDE em 2 Andares & Seletor Embutido)

### Adicionado & Alterado
- **Etapa 48 (`e48-fechada` `39894ad` + polimento `0e0eb89` — ADR 0037):** Barra de digitação estilo Antigravity IDE adaptada ao Design System *Atelier Editorial Ancorado* (`RF-117`–`RF-119`, `RNF-42`):
  - **Composer em 2 Andares de Contorno Duplo:** `ChatInputBar` (`ConversaScreen.kt`) e `LexiGlassInputBar` (`LexiDesignComponents.kt`) sobre `colors.background` (eliminando faixa retangular atrás do composer) com canal externo de `4.dp` (`tokens.radiusModal + 4.dp`), cartão interno `colors.card` (`tokens.radiusModal`) e campo `BasicTextField` (`conversa_text_input`, 1–5 linhas, largura total `>= 260.dp` em `360.dp`, `Alignment.TopStart` estável, `Modifier.lexiClarityMask()`).
  - **`LexiProviderSelector(composerMode = true)` Embutido:** helper `resolveAiModelShortName(config)` exibindo `ponto + provedor + modelo curto + ⌄` ao lado de `+` (`chat_attach_button`), removendo o seletor redundante da `LexiTopBar` da aba Conversa (preservando `top_bar_new_chat_button`).
  - **Ergonomia Direita de Voz & Envio:** com input vazio, Microfone (`push_to_talk_button`) + botão circular principal Hands-Free (`hands_free_toggle_button`, ícone `GraphicEq` com `.gentlePulse`); ao digitar, morphing para botão circular Enviar (`conversa_send_button`, `ArrowUpward`); durante geração, `chat_stop_generation_button` circular.

### Pré-Voo & Verificação (`v2.6.0`)
- Validado pós-última edição com `bash scripts/check_design.sh`, `python3 -m unittest scripts/test_server_tts.py -v`, bateria global `:app:testDebugUnitTest`, `:app:assembleDebug` + `:app:assembleRelease` R8 e auditoria zero-segredos DEX.

---

## [2.5.0] — 2026-11-29 (Etapas 43, 43.1, 44, 45, 46 e 47 — Navegação Drawer Estilo Gemini, Controle Nativo de IA, Blindagem & Workspaces de Plugins)

### Adicionado & Alterado
- **Etapa 43 (`e43-fechada` — ADR 0034):** Controle Nativo de IA (`Stop` cooperativo com resposta parcial, `Regenerate`, `Edit & Resubmit`), transparência/exclusão temporária de documento no próximo turno, `ChatDraftStore`, `com.example.ui.ux` (`ReducedMotionProvider`, `LexiHaptics`, `tnum`), `ConnectivityStatusObserver` (`offline_status_pill`), `LlmCircuitBreaker` + `correlationId`, e retenção ética (`Quiet Hours` + `gentle_reengagement_banner`).
- **Etapa 43.1 (`e44-fechada`):** Blindagem de exceções com `CancellationException` + `AppErrorReporter` em `BaseViewModel`, single-probe em `HALF_OPEN` no `LlmCircuitBreaker`, proteção contra exceções inesperadas na `FallbackChain`, `isDeviceOnlineState` + `sharedLlmManager` em `LexiCoreBridge`, `plugin_offline_status_pill` e botão `Stop` nos workspaces de IA.
- **Etapas 44, 45 e 46 (`e44-fechada`, `e45-fechada`, `e46-fechada` — ADR 0035):** Navegação por Drawer Estilo Gemini completa (`RF-99`–`RF-116`, `RNF-37`–`RNF-41`):
  - **Histórico Local & Room `9 → 10`:** `isPinned`, `titleSource` (`DEFAULT`/`AUTO`/`USER`), índice composto `(isPinned, atualizadaEm)`, busca SQL escapada com debounce `250 ms`, reuso da conversa livre vazia e título automático assíncrono pós-1ª resposta IA (`NATIVE` heurístico + nuvem).
  - **Drawer Responsivo & Seção Plugins:** `ModalNavigationDrawer` `< 840.dp` e painel lateral permanente colapsável `>= 840.dp` (`280.dp`), filtros (Fixadas / Com documento / Idioma), menu `⋮` (Renomear / Fixar / Excluir) e seção `"Plugins"` (pin primeiro, máx. `5` + `"Ver todos (N)"` / `"Explorar plugins"`).
  - **Cutover Fase 3:** `LexiProviderSelector` (`chat_ai_status_chip`, submenu de modelos Gemini, Custom, Ollama, Offline, desabilitado em streaming) + `top_bar_new_chat_button` na `LexiTopBar`, botão `+` (`chat_attach_button`) no `ChatInputBar`, saudação editorial centralizada (`chat_empty_editorial_greeting`) e `NavStyle.DRAWER` padrão com alternância `DRAWER ↔ DOCK` em `AjustesScreen`.
- **Etapa 47 (`e47-fechada` — ADR 0036):** Harmonização visual, micro-interações e performance nos **13 workspaces de plugins** + `PluginStoreScreen.kt` (`0` botões M3 crus, `13/13` `LocalLexiTokens.current`, `MaterialTheme.typography.*` + `tnum`, `horizontalEdgeFade`, `LexiCopyMorphButton`, `LexiInlineConfirmButton`, `LexiBreathingStatusRow`, `.lexiClarityMask()`, `@Immutable`, `Modifier.intentPrefetch` + `OptimisticQueueController` no FSRS).

### Corrigido (`BUR-09`, `BUR-10`, `BUR-12`, `BUR-13`)
- Eliminado vazamento de `viewModelScope` (`clearForTest()`) e `PiperOfflineEngine` (`piper.release()`) em testes Unit/Robolectric (`OfflineAudioErrorAndLocalChatFixTest`, `OfflineDigitalInkOcrE24Test`, `InstantPerformanceEngineE41Test`, `UxReorganizationI06Test`) + `forkEvery = 40L` / `maxParallelForks = 1` em `app/build.gradle.kts`, resolvendo a causa-raiz do `AppNotIdleException` (`BUR-13`) na bateria global (`79` suítes / `365/365` verdes).

### Pré-Voo & Verificação (`v2.5.0`)
- Validado pós-última edição com `bash scripts/check_design.sh` (`0` violações), `python3 -m unittest scripts/test_server_tts.py -v` (`7/7` OK), suíte Android completa `:app:testDebugUnitTest`, `:app:assembleDebug` + `:app:assembleRelease` (`lintVitalRelease` + R8 + varredura DEX `APK_SECRET_HITS=0`) e emulador `Medium_Phone_API_37.0` (`0` crashes).

---

## [2.3.0] — 2026-11-28 (Etapas 42 e 41 — `e42-fechada`, `e41-fechada` / Motor de Voz Híbrido & Motor de Performance Instantânea)

### Adicionado & Alterado
- **Etapa 42 (`e42-fechada` — ADR 0033):** Motor de Voz Híbrido Multi-Idioma (`RF-87`–`RF-91`, `RNF-34`):
  - **Backend Proxy Unificado (`server.py` — `POST /api/tts`):** suporte a Google Cloud TTS (`Chirp3-HD-*` sem `ssml`/`speakingRate`/`pitch` no payload e ajuste de velocidade no player; `Neural2-*` com `speakingRate`), Azure AI Speech (SSML com `escape_xml_ssml` contra XML Injection) e Gemini Native TTS (`gemini-2.5-flash-preview-tts` com encapsulamento `audio/L16` → WAV RIFF), limite de `1.000` caracteres e zero chaves no APK (`test_server_tts.py`: **7/7 OK**).
  - **Pipeline Android (`com.example.core.tts`):** `SpeechFormatter` + `SentenceStreamBuffer` ($\ge 25$ chars), `TtsDiskCache` LRU (`50 MB`, SHA-256), `NetworkValidator` (`0 ms` skip offline via `NET_CAPABILITY_VALIDATED`), `OnlineTtsEngine` (timeout `4,5s` + BYOK Gemini opcional), `PiperOfflineEngine` (Sherpa-ONNX `OfflineTts` via reflexão segura com Lazy Load, `numThreads = 2`, auto-release `60s`, `onTrimMemory`, download via `WorkManager` + SHA-256), `SystemTtsEngine`, `UnifiedAudioPlayer` (`Channel(2)`, `MediaPlayer.PlaybackParams` + `AudioTrack`, `AudioFocus`, `ACTION_AUDIO_BECOMING_NOISY`, barge-in `< 100 ms`) e `HybridTtsRouter`.
  - **UX em Ajustes:** card *Voz & Leitura Híbrida* (Básico: Modo, Velocidade `0.8x–1.5x`, Piper download/remover, Testar Voz) e *Voz na Nuvem* (Avançado: provedor Google/Azure/Gemini, vozes por idioma nos 7 presets, `stylePrompt`, URL HTTPS do proxy e limpeza de cache).
- **Etapa 41 (`e41-fechada` — ADR 0032):** Motor de Performance Instantânea, Espelho Bilíngue com Áudio Inline & Conexão Afetuosa (`RF-81`–`RF-86`, `RNF-33`):
  - **Módulo Isolado `com.example.ui.perf`:** `Modifier.intentPrefetch` (`PointerEventType.Press` não-consumitivo conectado a `SpeechManager.prefetchAudio()` → `HybridTtsRouter.prefetchSentence()`), `OptimisticQueueController` (avanço FSRS no frame 0, trava de duplo clique e rollback com `reviewLemmaWithFsrsOptimistic`) e `ProgressiveWindowState` (pré-carregamento aos 75% do scroll no Léxico).
  - **Caches L1/L2 & I/O Assíncrono:** L1 RAM LRU puro em Kotlin em `TtsAudioCache` (`4 MB`) e `LemmaCacheManager` (`64` entradas), `LemaDao.getLemaById` sem JOIN em `VocabularyRepository`, persistência JSONL serializada em `Dispatchers.IO` no `AppMetricsTracker`, bolha otimista por UUID em `BaseViewModel.messages` (`mergeOptimisticMessages`) e SWR com TTL de 6h para modelos públicos Gemini (`lexicage_swr_prefs`, sem API keys).
  - **Estado Granular, GPU-Only & Espelho Bilíngue Inline:** `ChatInputBar`, `ConversaTabHost` e `WritingLabTabHost` isolados (evitando recomposição na raiz durante digitação ou streaming), debounce `200ms` em `Dispatchers.Default` no Pareto de `WritingLabViewModel`, Waveform (`scaleY`), barra de leitura (`scaleX`), `lexiShimmer` (`drawWithCache` + `onDrawBehind`) e botão 🔊 inline ($\ge 48\,\text{dp}$, suprimido sob Foco Auditivo) por bloco no espelho bilíngue de `ConversaScreen`.

### Verificação de Pré-Voo & Entrega (`v2.3.0`)
- `python3 -m unittest scripts/test_server_tts.py -v`: **7/7 testes passando**.
- `bash scripts/check_design.sh`: **0 violações** (`baseline: 0`).
- `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease`: **68 suítes, 325/325 testes passando** (`0` falhas, `0` erros, `0` pulados), `lintVitalRelease` limpo.
- **Auditoria de Segredos no APK R8 (`app-release-unsigned.apk`):** `APK_SECRET_HITS=0`.
- **Artefatos:** `lexicage-ai-v2.3.0-debug.apk` (`108 MB`, `versionCode = 230`, `versionName = "2.3.0"`, `apksigner verify` Scheme v2 OK), `app-release-unsigned.apk` (`86 MB`, R8 ativo) e `v2.3.0-r8-qa.apk` (`86 MB`, Scheme v2/v3 OK).
- **Emulador (`Medium_Phone_API_37.0`):** Rodada A (Debug `versionCode=230` / `versionName=2.3.0`: Conversa, Léxico, Escrita, Ajustes Básico + Avançado) e Rodada B (R8 Release `v2.3.0-r8-qa.apk`: Conversa, Léxico, Ajustes Básico) concluídas com **0 crashes** (`AndroidRuntime:E` / `FATAL:E` vazios).
- **Migrations Room:** `0` desde `v2.2.0` (schema permanece em v9; rollback seguro imediato para `v2.2.0` ou `e40.1-fechada`).

---

## [2.2.0] — 2026-11-28 (Etapas 34 a 40.1 — `e40.1-fechada` / Hierarquia Calma, Conversa Bilíngue & Micro-Interações Táteis)

### Adicionado & Alterado
- **Etapa 34 (`e34-fechada`):** Integração com Hugging Face Router / Token HF, correções de QA e estabilização completa da suíte de testes.
- **Etapa 35 (`e35-fechada`):** Conformidade WCAG 2.2 AA nos 6 temas dinâmicos Liquid Glass e polimento UI/UX.
- **Etapa 36 (`e36-fechada`):** Resiliência de chat online/on-device, preservação do erro primário em `FallbackChain` e prompt compacto on-device para modelos GGUF locais (`0.5B`–`1.7B`).
- **Etapa 37 (`e37-fechada` — ADR 0028):** Ajustes Básicos Limpos e Modo Avançado em foco total.
- **Etapa 38 (`e38-fechada` — ADR 0029):** Hierarquia visual por objeto de foco único (`RF-68`), `LexiTopBar` contextual (`RF-69`), escala visual calma desacoplada de alvos de toque $\ge 48\,\text{dp}$ (`RF-70`), `LexiGlassBottomDock` silencioso (`RF-71`) e cabeçalhos secundários compactos (`RF-72`).
- **Etapa 39 (`e39-fechada` — ADR 0030):** Redesign da Conversa (`RF-73`–`RF-76`, `RNF-31`) — início limpo sem saudação estática artificial, pílula translúcida de documento ativo acima da barra de entrada, persona amigável adaptada ao nível CEFR em `ContextPackBuilder` e Espelho Bilíngue Nativo com alternância de tradução, TTS contínuo e exploração léxica por toque.
- **Etapa 40 & 40.1 (`e40-fechada`, `e40.1-fechada` — ADR 0031):** Catálogo de micro-interações táteis (`LexiMicroInteractions.kt`, `RF-77`–`RF-80`, `RNF-32`) — morphing Microfone ↔ Enviar, gravação Waveform inline, indicadores deslizantes no dock e `LexiSegmentedControl`, Inline Confirm, Copy Morph com pulso de reset, Undo Banner com timer cancelável, Hold-to-Confirm, `Modifier.horizontalEdgeFade` com `CompositingStrategy.Offscreen` + `BlendMode.DstIn`, suporte a `BonusWord` multi-palavra e vínculo automático do documento de exemplo *Il Gattopardo*.

### Corrigido (Pré-Voo R8 / Release)
- **`app/proguard-rules.pro`:**
  - Adicionado `-dontwarn com.gemalto.jp2.JP2Decoder` para dependência JPEG2000 opcional do `pdfbox-android` durante `:app:minifyReleaseWithR8`.
  - Restringidas as regras `-keep @androidx.compose.runtime.Immutable` e `@Stable` a `com.example.**`, evitando retenção indevida de interfaces `@Stable` do Jetpack Compose (`ModifierLocalProvider`) que causava `IncompatibleClassChangeError` no startup do APK minificado por R8.

### Verificação de Pré-Voo & Entrega (`v2.2.0`)
- `bash scripts/check_design.sh`: **0 violações** (baseline `0`).
- `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease`: **66 suítes, 306/306 testes passando** (`0` falhas, `0` erros, `0` pulados), `lintVitalRelease` limpo.
- **Artefatos:** `lexicage-ai-v2.2.0-debug.apk` (`108 MB`, `versionCode = 220`, `versionName = "2.2.0"`, `apksigner verify` Scheme v2 OK) e `app-release-unsigned.apk` (`86 MB`, minificado por R8).
- **Emulador (`Medium_Phone_API_37.0`):** Rodada A (`debug`, 5 abas + morphing Microfone → Enviar + Modo Avançado) e Rodada B (smoke test do build minificado por R8 nas 5 abas + Modo Avançado) concluídas com **0 crashes** (`AndroidRuntime:E` / `FATAL:E` vazios).
- **Migrations Room:** `0` desde `v2.1.3` (rollback seguro imediato para `v2.1.3` ou `e40.1-fechada`).

---

## [2.1.3] — 2026-11-26 (Etapa 33 — e33-fechada / Integração de Telemetria e UX com Microsoft Clarity sob Opt-in Estrito)

### Adicionado
- **Integração com Microsoft Clarity Compose (`com.microsoft.clarity:clarity-compose:3.10.0`):**
  - Módulo `ClarityAnalyticsManager` centralizando inicialização não-bloqueante, consentimento do usuário e execução segura contra falhas (`try-catch`).
  - **Consentimento Opt-in Obrigatório (`RF-64`):** Coleta desativada por padrão (`false`). Novo card em **Ajustes → Preferências** com switch e texto informativo sobre telemetria e mapas de calor anônimos, com persistência em `SharedPreferences` e alvos WCAG $\ge 48\,\text{dp}$.
  - **Mascaramento Incondicional de PII (`RF-65`):** `Modifier.lexiClarityMask()` aplicado em superfícies críticas:
    - Caderno de Escrita (`WritingLabScreen`: canvas de caligrafia livre e campo de digitação de rascunho).
    - Conversa & Chat (`ConversaScreen`: histórico de mensagens e campo de entrada).
    - Ajustes (`AjustesScreen`: chaves de API Gemini e Provedor Customizado).
  - Regras ProGuard/R8 adicionadas em `app/proguard-rules.pro` (`RNF-27`).
  - Suíte de testes unitários `ClarityAnalyticsManagerTest` validando opt-in, persistência e encadeamento de modificadores.

---

## [2.1.2] — 2026-11-26 (Etapa 32 — e32-fechada / Diagnóstico de Saúde API vs. App em 1 Clique)

### Adicionado
- **Sonda `ApiHealthDiagnostic` (`ApiHealthDiagnostic.kt` + `AjustesScreen.kt`):**
  - Botão **"🩺 Diagnosticar Conexão (API vs. App)"** (`btn_run_api_health_check`) em **Ajustes → Assistente IA** que testa o provedor ativo (Gemini, OpenRouter, OpenCode, Groq, Ollama ou LLM Local) e classifica objetivamente a responsabilidade em 6 vereditos:
    - `🟢 TUDO OK`, `💳 SEM CRÉDITO / COTA` (`402`/`429`/billing), `🔑 CHAVE INVÁLIDA` (`401`/`403`), `🌐 PROVEDOR INSTÁVEL` (`404`/`5xx`), `📡 REDE / APARELHO` (DNS/timeout) ou `🐞 POSSÍVEL BUG NO APP` (`400`/parse/exceção interna).
  - Registra cada sonda no `AppMetricsTracker` e mascara credenciais via `SensitiveDataRedactor`.
  - Testes em `ApiHealthDiagnosticE32Test` + `lexicage-ai-v2.1.2-debug.apk` verificado com `apksigner`.

---

## [2.1.1] — 2026-11-26 (Etapa 31 — e31-fechada / Suporte Nativo a OpenCode Inference API & OpenRouter)

### Adicionado
- **OpenCode (`https://opencode.ai/inference/openai/v1`) & OpenRouter (`https://openrouter.ai/api/v1`) em `OpenAiCompatLlmBackend` + `AjustesScreen`:**
  - Headers oficiais do OpenRouter (`HTTP-Referer: https://lexicage.app`, `X-Title: LexiCage AI`) anexados automaticamente em `complete` e `stream`.
  - Descoberta dinâmica de modelos (`OpenAiCompatLlmBackend.fetchAvailableModels`) com suporte à rota oficial do OpenCode (`https://opencode.ai/inference/v1/models`) e OpenRouter (`https://openrouter.ai/api/v1/models`) + `DropdownMenu` legível nos 6 temas.
  - Presets de 1 toque (**OpenCode**, **OpenRouter**, **Groq**, **OpenAI**), atalhos diretos para criar API Key (**OpenCode Console** e **OpenRouter Keys**) e chips de modelos recomendados (`openrouter/auto`, `google/gemini-2.5-flash`, `llama-3.3-70b-versatile`, `gpt-4o-mini`).
  - Testes em `OpenCodeAndOpenRouterE31Test` + `ConversaAndProviderSelectE23Test` + `lexicage-ai-v2.1.1-debug.apk` verificado com `apksigner`.

---

## [2.1.0] — 2026-11-26 (Etapa 30 — e30-fechada / Polimento UX Tablet, Telemetria de Desempenho & Aceleração `-O3 -DNDEBUG` do `llama.cpp`)

### Corrigido / Adicionado
- **Performance GGUF On-Device (`CMakeLists.txt` + `LLMManager.kt`):**
  - Forçado `-O3 -DNDEBUG` na compilação de `ggml`, `llama` e `llama_android` mesmo em builds `debug`, eliminando o gargalo de 5×–8× causado por `CMAKE_BUILD_TYPE=Debug` / `GGML_ASSERT` no ARM64.
  - Adicionado timeout dedicado de `120s` (`NATIVE_TUTOR_TIMEOUT_MS`) para `LLMProvider.NATIVE` (cobrindo carga inicial + prefill), mantendo `45s` para APIs em nuvem.
- **Telemetria Local de Desempenho (`AppMetricsTracker.kt` + Central de Diagnóstico):**
  - Novo coletor `AppMetricsTracker` em `filesDir/diagnostics/metrics_log.jsonl` (0 migrations Room) registrando latência total, **TTFT** (tempo até 1º token), `tok/s`, carga de modelos GGUF e resultados de `FallbackChain` com redação de dados sensíveis (`SensitiveDataRedactor`).
  - Card de resumo de métricas em **Ajustes → Dados** (`diagnostics_metrics_summary`) e exportação unificada **Erros + Métricas** no botão `"Copiar Relatório"`.
- **Polimento UX no Tablet (`AjustesScreen`, `NativeLlmCatalogCard`, `ConversaScreen`, `MainActivity`):**
  - `DropdownMenu` de modelos Gemini estilizado com `containerColor = colors.card`, borda `colors.border` e texto `colors.textPrimary` / destaque `colors.accentSoft` nos 6 temas.
  - Fluxo guiado de 2 passos para modelos com licença Hugging Face (`Gemma 3 1B`): botões **"1. Aceitar Licença"** (`https://huggingface.co/{hfRepoId}`), **"2. Token HF"** e **"Gerar Token no Hugging Face"** (`https://huggingface.co/settings/tokens`).
  - Contagem de palavras usadas na Conversa agora conta palavras únicas na pílula e exibe chips agrupados no formato **`3x ciao`** no breakdown (`computeUserWordFrequencies`).
  - Removido `.imePadding()` duplicado em `ConversaScreen` e ocultado `LexiGlassBottomDock` enquanto o teclado IME estiver visível em `MainActivity`, eliminando o espaço em branco acima do teclado.
- **Verificação & Release `v2.1.0`:** `scripts/check_design.sh` = 0 violações; `UxPolishAndMetricsE30Test` + regressão LLM/GGUF verdes; `lexicage-ai-v2.1.0-debug.apk` recompilado com `-O3 -DNDEBUG` e verificado com `apksigner`.

---

## [2.0.2] — 2026-11-26 (Etapa 29 — e29-fechada / Hotfix Gemini 4 Ranking Oficial & Timeout por Tentativa)

### Corrigido
- **Ranking Oficial Gemini 4 (`LLMManager.rankGeminiChatModels`):** prioriza `gemini-4-hydrogen` > `gemini-4-neon` > `flash` > `gemini-4-argon` > `gemini-4-carbon`, alinhado à documentação oficial (`aistudio.google.com/docs/get-started.md`), evitando seleção automática do modelo pesado `gemini-4-argon` por desempate alfabético.
- **Timeout por Tentativa vs. Global (`LlmBackendArchitecture.kt` / `LLMManager.kt`):**
  - Adicionado `perAttemptTimeoutMs = 15_000L` em `GeminiLlmBackend` (`complete` e `stream`) para falhar rápido e acionar o fallback (`gemini-2.5-flash` / `gemini-2.5-flash-lite` / `gemini-4-hydrogen`) quando um modelo ficar lento ou em fila de `HTTP 503`.
  - Elevado `GLOBAL_TUTOR_TIMEOUT_MS` e `FallbackChain` default de `25_000L` para `45_000L`.
- **Testes & Release `v2.0.2`:** novo teste `Gemini4RankingAndTimeoutE29Test` + regressão LLM/GGUF verde + `lexicage-ai-v2.0.2-debug.apk` verificado com `apksigner`.

---

## [2.0.1] — 2026-11-25 (Etapa 28 — e28-fechada / Hotfix Chat API Gemini 429 + `llama.cpp v1.0.0` com suporte nativo a `Qwen3` / `Gemma3` GGUF)

### Corrigido
- **Motor GGUF Nativo (`llama.cpp v1.0.0` — suporte a `Qwen3` e `Gemma3`):**
  - Atualizado `app/src/main/cpp/llama.cpp` da revisão de 2024 para **`v1.0.0`**, adicionando suporte nativo às arquiteturas `LLM_ARCH_QWEN3`, `LLM_ARCH_QWEN3MOE`, `LLM_ARCH_GEMMA3` e `LLM_ARCH_GEMMA3N`.
  - Migrado `llama_android_jni.cpp` para a API oficial `v1.0.0` (`llama_model_load_from_file`, `llama_init_from_model`, `llama_vocab`, `llama_memory_clear`, `llama_sampler_chain_*`, `llama_model_chat_template`) e exposto `nativeGetLastError()` em `GgufInferenceEngine` / `NativeLlmManager` para diagnóstico real de falhas nativas na UI.
  - Recompilado `libllama_android.so` (`arm64-v8a` 6,43 MB e `x86_64` 6,84 MB).
- **Gemini API (`ERR-LLM-RATE-LIMIT-429`):**
  - `GeminiLlmBackend.initialCandidateModels`: priorizados os modelos estáveis (`gemini-2.5-flash`, `gemini-2.5-flash-lite`, `gemini-flash-latest`) imediatamente após o modelo principal, antes do restante de `discovered`.
  - `LLMManager`: configurado `maxNon404Attempts = 4` em produção para percorrer todos os modelos estáveis quando o modelo selecionado (ex: `gemini-3.6-flash`) retornar `HTTP 429`, mantendo a regressão P1 100% verde.
- **Release `v2.0.1`:** `lexicage-ai-v2.0.1-debug.apk` (113 MB) verificado com `apksigner` (Scheme v2).

---

## [2.0.0] — 2026-11-25 (Etapas 24 a 27 — e27-fechada / OCR 100% Offline, Graduação dos Módulos Beta, Google Docs & Observabilidade)

### Adicionado / Graduado
- **OCR 100% Offline via ML Kit Digital Ink Recognition (`RF-53`, `RF-54` — ADR 0023 / E24):**
  - Captura de timestamps monotônicos por ponto em `CanvasStroke` (`DrawingCanvas.kt`) e reconhecimento manuscrito local on-device nos 7 idiomas de `LanguagePreset` (`it`, `pt-BR`, `es`, `en-US`, `fr`, `de`, `ja`) com download sob demanda (~20 MB/idioma).
  - Novo serviço isolado `OfflineDigitalInkOcrService.kt` (`OfflineHandwritingRecognizer` + `MlKitDigitalInkRecognizer` `19.0.0`) e integração no `WritingLabViewModel` + botão `button_download_offline_ocr_model` ≥ `48dp`.
- **`ObsidianVaultSync` Graduado (`RF-55`, `RF-56` — ADR 0024 / E25):**
  - Seletor real de pasta SAF (`OpenDocumentTree` + permissão persistível) gravando 1 nota `.md` atômica por lema via `DocumentFile` com frontmatter YAML (`lexicage_managed: true`) e wikilinks `[[...]]`, preservando notas manuais do usuário e sanitizando path traversal (`..`, `/`, `'`).
  - Graduado no catálogo (`version = 2.0.0`, `isExperimental = false`).
- **`AnkiNotionConnector` Graduado (`RF-57`, `RF-58` — ADR 0025 / E26):**
  - Exportação `.tsv` real via SAF (`#separator:tab`, `#html:true`, `#tags column:4`) com filtros SRS (`ALL`, `DUE_REVIEW`, `MASTERED`).
  - Botão "Testar Webhook" (`https://`), retry em erros transitórios (`5xx`) e histórico persistido do último sync (`SharedPreferences`).
  - Graduado no catálogo (`version = 3.0.0`, `isExperimental = false`).
- **`LyricWordSync` Graduado (`RF-59`, `RF-60` — ADR 0026 / E27):**
  - Importação local de áudio (`.mp3`/`.m4a`/`.ogg` via SAF) + parser polimórfico `.lrc` / JSON `word_timestamps` (`Whisper`/`faster-whisper`), persistência local em JSON (`filesDir`, 0 migrations Room), player real (`MediaPlayer` com `DisposableEffect`), modo cloze e captura 1-toque para SRS.
  - Graduado no catálogo (`version = 2.0.0`, `isExperimental = false`).
- **Google Docs Connector & Observabilidade Local (ADR 0021 / ADR 0022):**
  - Conector Google Docs API v1 (`drive.file`, multi-abas, `batchUpdate` com `writeControl`, plugin #13) e telemetria local de erros (`AppErrorReporter` + `SensitiveDataRedactor`).
- **Pré-Voo & Release `v2.0.0`:**
  - `scripts/check_design.sh` = **0 violações**; 22/22 testes de `E24–E27` verdes + regressão validada; `lexicage-ai-v2.0.0-debug.apk` empacotado com `libllama_android.so` e verificado via `apksigner` (Scheme v2).

---

## [1.9.0] — 2026-11-24 (Etapas 20 a 23 — e23-fechada / Auditoria Multi-idioma, Plugins, GGUF/JNI & Polimento Final)

### Corrigido / Adicionado
- **Polimento Final, Testes Compose & Release `v1.9.0` (E23):**
  - `ProviderSelectCard` (`AjustesScreen.kt`): superfície não selecionada ajustada para `colors.surface` (com `tokens.radiusMedium`), garantindo separação visual limpa contra `colors.card` em todos os 6 temas (especialmente `Cupertino Pure`).
  - `ConversaAndProviderSelectE23Test`: teste Compose validando atualização dinâmica da saudação localizada em `ConversaScreen` (`it` → `en` → `es` → `ja`) e auditoria do `ProviderSelectCard` nos 6 temas.
  - Regressão completa validada: **49 suítes, 222 testes, 0 falhas**; APK `lexicage-ai-v1.9.0-debug.apk` (86 MB) gerado com `libllama_android.so` (`arm64-v8a` e `x86_64`) e assinado (`apksigner` v2 verificado).
- **Motor GGUF/JNI: Streaming Seguro, Template via Metadados GGUF & Guarda de RAM `1.4×` (ADR 0021 — E22):**
  - `llama_android_jni.cpp`: unificados `nativeGenerate` e `nativeGenerateStream` em `run_gguf_generation` com emissão token-a-token segura para UTF-8 (`pop_valid_utf8_prefix`/`sanitize_utf8_for_jni`), proteção `ExceptionCheck()`/`ExceptionClear()` no callback JNI e realocação dinâmica em `decode_token_piece`.
  - `nativeFormatChatTemplate`: leitura de `general.architecture`, `general.name` e `tokenizer.chat_template` (buffer 8192 bytes) direto dos metadados GGUF (suportando Gemma e Qwen3 `/no_think` mesmo com arquivos renomeados) e fallback explícito para `chatml`.
  - `NativeLlmManager`: guarda de RAM reforçada com piso mínimo `1.4×` o tamanho do arquivo GGUF e mensagem sugerindo quantização menor (`Q4_K_M`).
  - Compilação nativa `libllama_android.so` verificada via `:app:buildCMakeDebug` (`arm64-v8a` e `x86_64`) + novos testes em `GgufJniAndStreamingE22Test`.
- **Plugins Multi-idioma, Metadados no `PluginRegistry` & Triagem `I-08` (ADR 0020 — E21):**
  - `GradedStorytellerWorkspace`, `SocraticCageRoleplayWorkspace` e `DialoghiContextualWorkspace` agora propagam `LanguagePresetRegistry.forCode(bridge.activeTargetLanguage)` nos prompts e cenários.
  - Adicionados metadados `isCuratedItalianOnly` e `isExperimental` ao `PluginDescriptor` / `PluginRegistry`, removendo o hardcode de plugins italianos em `PluginCatalogCard` e sinalizando `Beta` nos módulos `I-08` (`AnkiNotionConnector`, `ObsidianVaultSync`, `LyricWordSync`).
- **Segurança & Persistência (P0):**
  - `PluginRegistry`: `notion_webhook_url` migrado para Android Keystore via `SecretCipher` (com migração transparente de valores em texto plano e validação `https://` na borda).
  - `LexiCageDatabase` v9: `exportSchema = true` + `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` e teste de migração `8 → 9` (`P0SecurityMigrationAndGgufTest`) comprovando 0 perda de progresso SRS.
- **Motor Nativo GGUF & Gemini Fallback (P0):**
  - `NativeLlmManager`: guard de RAM livre (`checkGgufMemoryBudget` via `ActivityManager.MemoryInfo.availMem`) antes de `nativeLoadModel`, telemetria de `tok/s` em `Log.i`, injeção automática de `/no_think` para modelos `qwen3` e seleção de template por família (`Qwen`/ChatML, `Gemma`, `Llama 3`).
  - `LLMManager`: fallback automático de até 8 modelos + auto-discovery em `HTTP 404` também no OCR multimodal (`performHandwritingOcr`).
- **Polimento Visual Atelier Editorial & Multilíngue:**
  - `ConversaScreen`: `userBubbleBrush` e `tutorAvatarBrush` usando variação tonal limpa de `colors.accent`; `BaseViewModel.messages` e `MainActivity.onAskHint` localizados nos 7 idiomas de `LanguagePreset`.
  - `LexicoScreen`: passo 2 do onboarding vazio consolidado em 2 ações diretas (`Enviar Documento` preservando `lexico_empty_add_content_btn` + `Colar Texto`) + exemplo; `LemmaTranslationEnricher` aceitando `LLMProvider.NATIVE`.
  - `AjustesScreen` & `PluginStoreScreen`: textos offline atualizados para `.litertlm ou .gguf`, `ProviderSelectCard` sem borda dupla, reset de scroll ao trocar aba/filtro na Loja e `LexiCoreBridge.activeTargetLanguage`.
- **Documentação (`docs/handoff/00..05.md`):**
  - Reescrita limpa com links relativos, glossário ADR-0007, referências por símbolo, tabelas de `testTag` extraídas do código e backlog priorizado único por área.
- **Escrita Multi-idioma & UX OCR Offline (ADR 0019 — E20):**
  - `WritingLabViewModel.analyzeConsolidatedText` e `BaseViewModel.runWritingAnalysis` agora repassam `activeSessionTargetLanguage` para `LLMManager.analyzeWriting`.
  - `generateNativeWritingAnalysis` tornado agnóstico de idioma com métricas universais (espaços duplicados, pontuação final, repetição lexical e contagem de palavras), restringindo regras ortográficas italianas exclusivamente a sessões em `it`.
  - `button_convert_ocr` em `DrawingCanvas` é desabilitado com aviso claro quando `provider == NATIVE && !allowCloudFallbackInNative`.
- **Léxico `LemmaTranslationEnricher` por Idioma & Throttling `NATIVE` (E20):**
  - Agrupamento estrito por idioma (`LanguagePresetRegistry.normalizeCode`) impedindo lotes mistos com idioma errado.
  - Redução automática de lote para `4` no modo `NATIVE` (`20` online) e pausa automática enquanto `NativeLlmManager.isRunningInference` estiver ativo.

---

## [1.8.0] — 2026-11-23 (Etapas 16 a 19 — e19-fechada / Consultoria UX & Retenção)

### Adicionado / Alterado
- **Onboarding Relâmpago 60s & Hierarquia em Ajustes (`RF-32`, `RF-33`, `RNF-14` — ADR 0018):**
  - `QuickStartOnboardingCard` inline (não-bloqueante) no estado vazio do `LexicoScreen` com escolha rápida de meta diária (`3 / 5 / 10`) e ações de 1 toque preservando todos os fluxos e `testTag`s.
  - Classificação `AjustesTabTier` + badge `ajustes_section_tier_badge` diferenciando *Preferências do Aluno* de *Avançado (IA & Rede)* em `AjustesScreen`.
- **Ritmo Semanal, Meta Flexível & Lembrete Gentil (`RF-29`, `RF-30`, `RF-31` — ADR 0017):**
  - `StudyRhythmRepository` com janela deslizante de 7 dias não-punitiva, meta diária flexível (`3 / 5 / 10` palavras) e preferência de lembrete opt-in (desligado por padrão, 0 migrations Room).
  - `DailyStudyReminderWorker` (`WorkManager` 24h) silencioso que suprime notificações quando desligado ou quando o aluno já estudou hoje.
  - Strip de Ritmo Semanal (`weekly_rhythm_strip`) no `DailyJourneyHeroCard` e controles acessíveis (`daily_goal_chip_*`, `switch_daily_reminder_enabled` ≥ `48dp`) em `AjustesScreen`.
- **Hub `Estúdio` por Intenção + Ponte FSRS → Conversa (`RF-27`, `RF-28`, `RNF-13` — ADR 0016):**
  - Classificador determinístico `StudyIntentGrouping` agrupando 12/12 plugins em 5 intenções de estudo (*Ler & Capturar*, *Memorizar*, *Falar & Ouvir*, *Dialogar & Vocabulário*, *Conectores Externos*) em `PT`/`IT` com `LexiSectionHeader`, preservando todos os filtros e `testTag`s.
  - Ponte de 1 toque `fsrs_practice_in_chat_btn` (`≥ 48dp`) em `FSRSFlashcardsWorkspace` via `LexiCoreBridge.onPracticeWordInChat` levando a palavra recém-revisada direto para o Tutor IA (`Conversa`).
- **Percurso Inteligente & Abertura Calma (`RF-25`, `RF-26`, `RNF-12` — ADR 0015):**
  - Motor puro `@Immutable` `DailyJourneyRecommender` determinando 1 próximo passo contextual (`CAPTURE_FIRST_TEXT` → `REVIEW_DUE` → `PRACTICE_IN_CHAT`) com suporte PT/IT.
  - Card Hero `daily_journey_hero_card` com CTA acessível (`≥ 48dp`) no topo do `LexicoScreen` e divulgação progressiva do gráfico `LexicalCageEvolutionChart` (`toggle_evolution_chart_btn`).
  - Limpeza da `LexiTopBar` ocultando a faixa duplicada de plugins por padrão (`showPinnedPluginsRow = false`), devolvendo ~40dp de área útil sem alterar nenhum `testTag` existente.

---

## [1.7.0] — 2026-11-22 (Etapa 15 — e15-fechada / BUR-08)

### Alterado / Adicionado
- **Migração para `litertlm-android:0.16.1` (`RF-23` — ADR 0014):**
  - Substituída a dependência depreciada `com.google.mediapipe:tasks-genai:0.10.35` por `com.google.ai.edge.litertlm:litertlm-android:0.16.1` (compatível com Kotlin `2.2.10`), eliminando 100% dos warnings de `LlmInference deprecated`.
  - `NativeLlmManager` migrado para `Engine`/`EngineConfig`/`Conversation`/`ConversationConfig`/`SamplerConfig` (agora respeitando `temperature`), preservando GPU Crash Guard síncrono (`commit()`), `onTrimMemory` e `Mutex`.
  - Streaming on-device real via `Conversation.sendMessageAsync(...)` plugado no slot `NativeOnDeviceLlmBackend.stream(...)`.
- **Downloads Resilientes em Foreground via `WorkManager` `2.12.0` (`RF-24` — `BUR-08` encerrado):**
  - Criado `NativeModelDownloadWorker : CoroutineWorker` com `ForegroundInfo(FOREGROUND_SERVICE_TYPE_DATA_SYNC)` e declaração de `SystemForegroundService` (`dataSync`) em `AndroidManifest.xml` para Android 14–16 (`targetSdk = 36`).
  - Preservadas retomada HTTP `Range` (`206`), validação SHA-256 (`lfs.oid`) e garantia STRIDE de nunca serializar `hfToken` no `Data` do WorkManager.
  - Criada suíte `LiteRtAndWorkManagerE15Test.kt` (4 testes verdes).

---

## [1.6.0] — 2026-11-22 (Etapa 14 — e14-fechada)

### Adicionado
- **Chat em 2 Fases com Streaming Real (`RF-21`, `RF-22`, `RNF-10` — ADR 0013):**
  - Extensão retrocompatível `LlmBackend.stream(...)` e `FallbackChain.runStream(...)` em `LlmBackendArchitecture.kt` com cancelamento cooperativo real no loop de leitura.
  - Streaming SSE em `GeminiLlmBackend` (`:streamGenerateContent?alt=sse` via header `x-goog-api-key`, ignorando `thought=true`), SSE em `OpenAiCompatLlmBackend` e NDJSON em `OllamaLlmBackend`.
  - Filtro incremental `ThinkTagStreamFilter` impedindo vazamento de blocos `<think>...</think>` para a bolha do chat durante streaming.
  - Prompts enxutos de Fase 1 (texto puro em italiano) e Fase 2 (`buildTutorAnalysisJsonSchema()` em `snake_case`) em `ContextPackBuilder.kt`.
  - Feature flag `LLMConfig.twoPhaseStreamingEnabled = true` persistida em `LlmSettingsRepository` e orquestração em 2 fases em `LLMManager.generateTutorTurn` com degradação graciosa (preserva 100% da resposta da Fase 1 com `verdicts = emptyList()` caso a Fase 2 falhe).
  - Suíte `TwoPhaseStreamingE14Test.kt` (6 testes cobrindo SSE, NDJSON, `<think>`, 2 fases, degradação graciosa e cancelamento).

---

## [1.5.0] — 2026-11-22 (Etapas E8 a E13 — e13-fechada)

### Adicionado
- **Arquitetura Unificada de Backends LLM (E9 — ADR 0008):** `LlmBackend`, `FallbackChain`, `LlmError`/`LlmResult`, `Call.await()` cancelável por coroutine e `TurnNormalizer` em `LlmBackendArchitecture.kt`.
- **Estúdio de Leitura em Blocos Paralelos (E9):** Segmentação local determinística com cobertura 100% do texto original italiano e enriquecimento paralelo (`Semaphore(3)`).
- **Schema JSON `snake_case` & Heurística Honesta (E10 — ADR 0009):** `buildTutorTurnJsonSchema()` com enum `GrammarRule`, CEFR estimado, sanitização de `rollingSummary`, e badge `Heurística Local` no Laboratório de Escrita quando offline.
- **Privacidade Offline & Criptografia BYOK (E11 — ADR 0010):** `SecretCipher` (AndroidKeyStore AES-256-GCM) para chaves Gemini/Custom/HF, header `x-goog-api-key` em 100% das chamadas Gemini, delimitadores `<texto>...</texto>` e flag `allowCloudFallbackInNative = false` por padrão.
- **Robustez On-Device (E12 — ADR 0011):** GPU Crash Guard síncrono (`commit()`), concorrência thread-safe (`ConcurrentHashMap`, `AtomicInteger`, proteção contra clique duplo), `onTrimMemory`, checagem de disco, retomada de downloads via HTTP `Range` (`206`) e verificação SHA-256 (`lfs.oid`).
- **Repositório Canônico de Configurações & Switches na UI (E13 — ADR 0012):** `LlmSettingsRepository` centralizando persistência criptografada e migração automática de modelos descontinuados (`gemini-2.0-flash` → `gemini-3.6-flash`, limpeza de modelos Groq obsoletos), mais switches acessíveis (`>= 48dp`) na tela de Ajustes para `ollamaEnabled` e `allowCloudFallbackInNative`.

### Corrigido
- **Bugs críticos de auditoria (E8 — ADR 0007):** Fallback offline não aprova mais lemas falsamente (`verdicts = emptyList()`), correção de `grammarTip` string/null no parser, OCR retorna `Result.failure` sem chave, `GgufInferenceEngine` sem resposta placeholder, `maxTokens = 2048` com orçamento de tokens, paginação em `fetchAvailableGeminiModels`, `UsageEvaluator` com diacríticos e índice invertido.
- **Limpeza de legado & `BUR-07` (E13):** Remoção de ~340 linhas duplicadas em `LLMManager.kt`, quebra de ciclo `NativeLlmManager ↔ LLMManager`, `rememberObservedConfig` sem reescrita em disco e estabilização de `MainActivityRealWorldJourneyE2ETest`.

---

## [1.4.0] — 2026-11-18 (Etapa 4 — e4-fechada)

### Adicionado
- **Estabilidade de Recomposição Compose 60/120 fps (`RF-17`):** Anotações `@Immutable` em todos os modelos de dados da interface (`VocabolarioItem`, `ImitazioneItem`, `FSRSCard`, `DialogoTurno`, `DialogoScenario`, `LemmaItem`, `ChatMessage`), eliminando recomposições redundantes do Jetpack Compose durante o scroll.
- **Motor Nativo Offline On-Device (`RF-18`):** Integração e compilação do motor C++ `llama.cpp` (`libllama_android.so` para `arm64-v8a` e `x86_64`) via JNI em `NativeLlmManager`, com fallback e autonomia 100% off-line combinada ao Room SQLite e cache TTS persistente.
- **Hardening de Segurança MASVS/STRIDE (`RF-19`):** Desativação de tráfego desprotegido em texto claro (`android:usesCleartextTraffic="false"` no `AndroidManifest.xml`), isolamento de componentes e reforço de regras no `proguard-rules.pro` protegendo métodos nativos JNI e schemas do Room contra ofuscação indevida.
- **Suíte de Testes de Estabilidade e Segurança:** Criação de `ModelStabilityAndSecurityTest.kt`, elevando a suíte para 63 testes unitários com 100% de sucesso (0 falhas, 0 erros).
- **Geração de APK Final Verificado (`RF-20`):** Compilação de pacote APK debug/release de 127 MB com motor nativo e zero violações de design system.

---

## [1.3.0] — 2026-11-18 (Etapa 3 — e3-fechada)

### Adicionado
- **Desacoplamento e Extração dos 5 Workspaces da Onda 2:** Módulos dedicados para `AnkiNotionConnectorWorkspace`, `ObsidianVaultSyncWorkspace`, `LyricWordSyncWorkspace`, `ShadowingProsodyLabWorkspace` e demais plugins em `com.example.ui.screens.plugins.*`.
- **Cache LRU de Áudio TTS em Disco (`BUR-04`):** Implementação de `TtsAudioCache` integrado diretamente em `SpeechManager.kt`, reduzindo a latência de sintetização para $< 100\,\text{ms}$ em repetições.
- **Suíte de Testes Automatizados de Acessibilidade WCAG 2.2 AA (`BUR-03`):** Criação de `ThemeContrastAccessibilityTest.kt` validando matematicamente a luminância relativa e contrastes em todos os 6 temas dinâmicos.
- **Segurança HTTPS em Webhooks Notion:** Bloqueio estrito no conector contra envio de requisições em HTTP desprotegido.
- **Padronização de Alvos de Toque:** Elevação de todos os seletores e botões interativos para `heightIn(min = 48.dp)`.

---

## [1.2.0] — 2026-11-18 (Etapa 2 — e2-fechada)

### Adicionado
- **Hero Liquid Glass Card no FSRS:** Redesign completo do cartão central em `FSRSFlashcardsWorkspace.kt` com raio de `24.dp`, menisco superior luminoso (*specular highlight*) e layout limpo.
- **Forma de Onda Acústica Contínua:** Renderização de ondas de voz em `ImitazioneShadowingWorkspace.kt` utilizando `Canvas` vetorial com curvas de Bézier cúbicas fluidas a 60 fps, reativas ao RMS da fala e com badge de concordância (94%).
- **Fluxo Dual-Balloon Literário em Storie & Filosofia:** Ao tocar em qualquer palavra no texto clássico de `StorieFilosofiaWorkspace.kt`, a interface abre simultaneamente a modal léxica (IPA + tradução imediata) e expande o balão/espelho completo do parágrafo em português.
- **Controle Segmentado em Cápsula Líquida:** Padronização dos filtros da `PluginStoreScreen.kt` em uma cápsula translúcida única com `LexiSegmentedControl`.
- **Dicionário & Explorador Lexical Dinâmico:** Desvinculação do teto estático de 5.000 palavras em `VocabolarioExplorerWorkspace.kt`, com catálogo progressivo e expansível.
- **Alto Contraste Dinâmico nos Diálogos:** Aplicação do token `userTextColor` (`#140F0C`) nos balões âmbar dos temas escuros em `DialoghiContextualWorkspace.kt`, garantindo legibilidade WCAG > 11:1.

### Removido
- Removidos cabeçalhos superiores redundantes em `FSRSFlashcardsWorkspace.kt` e `ImitazioneShadowingWorkspace.kt`.
- Removidas menções fixas a "5.000 palavras" no código e na documentação.

### Corrigido
- Alinhamento das asserções de testes do Robolectric com a matriz oficial dos 6 temas dinâmicos.
- Migração de ícones de navegação e áudio para `Icons.AutoMirrored` para suporte a layouts bidirecionais (RTL).

---

## [1.1.0] — 2026-11-17 (Etapa 1 — e1-fechada)

### Adicionado
- **Guia Canônico de Portabilidade Liquid Glass:** Documento mestre [`docs/guia-liquid-glass-portabilidade.md`](docs/guia-liquid-glass-portabilidade.md) com decomposição da física em 4 camadas e Starter Kits para Jetpack Compose, Tailwind CSS e SwiftUI.
- **Componente Canônico `LiquidAdaptiveBubble`:** Balão conversacional fluido com redimensionamento vertical contínuo (`wrapContentHeight()`), auto-scaling tipográfico (> 250 caracteres) e eliminação de overflow.
- **Matriz Canônica dos 6 Temas Dinâmicos:** 3 temas claros (*Cupertino Pure*, *Pergaminho Editorial*, *Sálvia Nórdico*) e 3 temas escuros (*Espresso Dark*, *Midnight Obsidian*, *Floresta Nórdica*) com contraste WCAG 2.2 AA.
- **ADR 0005:** Formalização da padronização e portabilidade do design system.

---

## [1.0.0] — 2026-11-15 (Etapa 0 — Fundação)

### Adicionado
- Fundação da arquitetura modular do LexiCage AI.
- Motor de inferência offline local com `llama.cpp` JNI.
- Banco de dados SQLite/Room com persistência local de lemas e histórias.
- Catálogo nativo dos 12 plugins do ecossistema.
- Design System inicial do Atelier Editorial Contemporâneo.
