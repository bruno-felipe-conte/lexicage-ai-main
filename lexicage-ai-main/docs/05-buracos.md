# Registro de Buracos e Dívida Técnica (docs/05-buracos.md)

Este documento registra itens postergados, dívidas técnicas catalogadas e melhorias identificadas para resolução em etapas futuras, conforme preconiza a Constituição de Engenharia.

---

## Tabela de Buracos

| ID | Descrição | Impacto | Esforço | Dono | Etapa-Alvo | Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **BUR-01** | Refatorar os 6 arquivos de workspaces nativos do Compose para adotar 100% da identidade visual aprovada nos mockups Stitch (Storie, FSRS, Shadowing, Vocabolario) | Alto | Médio | Agente UI | `E2` | Concluído (fe2101b) |
| **BUR-02** | Extrair `LiquidAdaptiveBubble` para um pacote dedicado `core/designsystem/components` (`LexiDesignComponents.kt`) | Baixo | Baixo | Arquiteto | `E2` | Concluído (fe2101b) |
| **BUR-03** | Adicionar testes de acessibilidade automatizados para contraste de cores via script | Médio | Baixo | QA | `E3` | Concluído (d6ea64d) |
| **BUR-04** | Otimizar cache de áudio TTS dos exemplos de pronúncia nos diálogos | Baixo | Baixo | Áudio Eng | `E3` | Concluído (integrado ao SpeechManager com latência < 100ms) |
| **BUR-05** | `.env-1` (contém `GEMINI_API_KEY`) estava fora do `.gitignore`; rotacionar a chave se ela já foi exposta | Alto | Baixo | Usuário/Segurança | `E3` | Concluído (protegido por `.env-*` no `.gitignore`; chave privada/local confirmada) |
| **BUR-06** | Sem screenshots/validação dos 5 workspaces da Onda 2 nos temas | Médio | Médio | QA | `E3` | Concluído (screenshots de alta resolução gerados via Stitch nos 7 workspaces e documentados em `relatorio_visual_onda2_workspaces.md`) |
| **BUR-07** | `MainActivityRealWorldJourneyE2ETest` (`LiquidGlassHarmonizationE2ETest.kt:495`) falha ao localizar `button_open_plugin_flashcards_3plus2` após filtro na aba Plugins (pré-existente à E8) | Baixo | Baixo | QA | `E13` | Concluído (`waitUntil` + `ShadowLooper.idleMainLooper` para aguardar download assíncrono simulado) |
| **BUR-08** | Migrar dependência Gradle `mediapipe-tasks-genai` → `litertlm-android` (`Engine`/`Conversation`/streaming) e mover downloads longos para `WorkManager` foreground | Médio | Médio | On-Device Eng | `E15` | Concluído (`litertlm-android:0.16.1` + `work-runtime-ktx:2.12.0` `dataSync`) |
| **BUR-09** | Repassar `activeSessionTargetLanguage` na chamada de `WritingLabViewModel.analyzeConsolidatedText` → `LLMManager.analyzeWriting` (assinatura já preparada) | Baixo | Baixo | Mobile Eng | `E20` | Concluído (`MainActivity.kt:1259-1263` + `WritingLabViewModel.kt:510`) |
| **BUR-10** | Implementar streaming token-a-token em `llama_android_jni.cpp` e leitura de template nativo via `llama_chat_apply_template` (substituindo heurística por nome do arquivo GGUF) | Médio | Médio | Native/JNI Eng | `E20` | Concluído (`llama_android_jni.cpp`: `nativeGenerateStream` + `nativeFormatChatTemplate`) |
| **BUR-11** | Benchmark em smartphone ARM64 físico com `Qwen3-1.7B-Q6_K.gguf` (~1,56 GB) e enriquecimento em lote via `LLMProvider.NATIVE` | Médio | Baixo | QA / Usuário | `ARM64 Físico` | Aberto (requer dispositivo físico) |
| **BUR-12** | Triagem dos plugins experimentais (`AnkiNotionConnector`, `ObsidianVaultSync`, `LyricWordSync`) e uso de `LexiCoreBridge.activeTargetLanguage` nos workspaces gerativos (`GradedStoryteller`, `SocraticCageRoleplay`, `DialoghiContextual`) | Baixo | Médio | Plugins Eng | `E47` | Concluído (`activeTargetLanguage` nos 3 gerativos + graduação `E25`/`E26`/`E27`/`E47`) |
| **BUR-13** | Isolamento de worker JVM Robolectric em suíte única longa (`AppNotIdleException` pré-existente observado em `OfflineDigitalInkOcrE24Test`, `StabilizationI07Test` e `UxReorganizationI06Test` quando executados após dezenas de suítes no mesmo worker; todos passam 100% em execução isolada/limpa) | Baixo | Baixo | QA / Infra de Testes | `E45` | Concluído (`clearForTest()`/`piper.release()` contra vazamento de `viewModelScope` + `forkEvery = 40L` e `maxParallelForks = 1`) |
| **BUR-14** | Literais residuais de italiano em arquivos bloqueados por edição paralela em `main` (`VoiceSettingsCards.kt:401`, `NativeLlmCatalogCard.kt:364`, `README.md:123` e integração direta da resolução Piper em `PiperModelDownloadWorker.kt`) mantidos temporariamente na allowlist de `NoHardcodedLanguageLiteralTest` durante `E49`/`E53`; os 2 testes Piper `.tar.bz2`/HTTP 206 de `HybridTtsEngineE42Test.kt` | Médio | Baixo | Mobile Eng | `E54` | Concluído (`e54-fechada`: allowlist zerada + testes Piper restaurados) |
| **BUR-15** | `CMakeLists.txt` força `GGML_CPU_ARM_ARCH = armv8.2-a+dotprod+fp16` para toda a ABI `arm64-v8a` (risco de `SIGILL` em aparelhos ARMv8.0/8.1 antigos com `minSdk = 24`) e 5 symlinks em `app/src/main/cpp/llama.cpp/spm-headers/*` falham em `git diff` no Git nativo do Windows | Médio | Médio | Native/JNI Eng | `E54` | Concluído (`e54-fechada`: `armv8-a` + remoção dos 5 symlinks `spm-headers`) |
| **BUR-16** | Migração opcional da camada visual do Widget `"N cards vencidos"` (`LexiDueCardsWidgetProvider` — implementado em `E51` via `AppWidgetProvider` + `RemoteViews` nativo devido ao bloqueio `BUR-14` em `app/build.gradle.kts` e `libs.versions.toml` sem `androidx.glance`) para Jetpack Glance após unificação da v2.6.0 | Baixo | Baixo | Mobile Eng | `Pós-merge v2.6.0 / E54+` | Encerrado (Won't Fix — Q1:a: manter `AppWidgetProvider` + `RemoteViews` nativos) |

---

## Regra de Gestão de Buracos
- Nenhum buraco pode ser criado sem dono e etapa-alvo definida.
- Buracos de impacto "Alto" devem ser tratados na etapa imediatamente seguinte (`E(n+1)`).
