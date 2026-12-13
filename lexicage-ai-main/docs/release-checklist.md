# Checklist de Pré-Voo & Release (`/release` — LexiCage AI `v2.8.0` / `e65-fechada`)

> **Data:** 07/12/2026  
> **Versão SemVer:** `2.8.0` (`versionCode = 280`)  
> **Tag Base de Fechamento:** `e65-fechada` (`f517268`, consolidando `e56-fechada`..`e65-fechada` desde `v2.7.0` / `e55-fechada`)  
> **Versão do Banco Room:** `v18` (migrations aditivas `MIGRATION_15_16`, `MIGRATION_16_17` e `MIGRATION_17_18`, schemas `16.json`, `17.json` e `18.json` exportados e validados)
> **Estado Fase 6:** `127` suítes / `638/638` testes aprovados, `assembleDebug` (`76.668.378` B), lint de design estendido `0/0`, App Startup + `baseline-prof.txt` (`21.886` regras) gerado no emulador `Medium_Phone_API_37.0` (`TotalTime` frio médio debug: `4884 ms`).

---

## 1. Critérios de Pré-Voo (Go / No-Go)

- [x] **Design System Linter estendido (`scripts/check_design.sh`):** `Violações atuais: 0 (baseline: 0)`, `EXIT: 0` (inclui `RoundedCornerShape(N.dp)` e `Color.White/Black`).
- [x] **Mapa de Conexões (`scripts/verificar-mapa.js`):** `OK: 46 nós e 59 conexões verificadas em docs/MAPA.md e docs/mapa.json.`, `EXIT: 0`.
- [x] **Testes Backend Python (`scripts/test_server_tts.py`):**
  - `python3 -m unittest scripts/test_server_tts.py -v` → **`17/17` OK** (`0.053s`).
- [x] **Suíte Completa Android (`:app:testDebugUnitTest` em `e65-fechada`):**
  - **`105` suítes, `494/494` testes aprovados (`0` falhas, `0` erros, `0` pulados)**, incluindo `E65ChatContentAttachmentsTest` (`6/6`, incluindo verificação geométrica `360dp` sem sobreposição) e `ConversaCleanStartAndBilingualMirrorE39Test`.
- [x] **Build Debug + Release R8 & Auditoria Zero-Segredos (`assembleDebug` + `assembleRelease` + DEX scan):**
  - `:app:assembleDebug` (`BUILD SUCCESSFUL`) → `app/build/outputs/apk/debug/app-debug.apk` (**`115.480.168` bytes**).
  - `:app:assembleRelease` com R8 + `isShrinkResources = true` + `lintVitalRelease` limpo (`BUILD SUCCESSFUL`) → `app/build/outputs/apk/release/app-release-unsigned.apk` (**`89.666.870` bytes**).
  - `app/build/generated/source/buildConfig/release/com/example/BuildConfig.java`: `VERSION_CODE = 280`, `VERSION_NAME = "2.8.0"`, `GEMINI_API_KEY = ""`.
  - Varredura zero-segredos sobre `classes*.dex`, `assets/` e recursos textuais do APK release (`SCANNED_FILES=207`): **`APK_SECRET_HITS=0`**.
- [x] **Segurança & Privacidade (OWASP MASVS / STRIDE):**
  - `usesCleartextTraffic="false"` e validação estrita `https://` preservados.
  - `Modifier.lexiClarityMask()` preservado no compositor; `FtsQuerySanitizer` sanitiza queries `MATCH` no Room FTS4.
  - Backup SAF v2 opera estritamente em modo *merge-only* (incluindo Tetris e `WordCard`).
  - Guarda de idioma `E65` (`BaseViewModel.resolveActiveChatLanguage`) bloqueia extração automática para o Léxico global em mismatch de idioma.
- [x] **Feature Flags / Isolamento de Entrega:**
  - `NavStyle` (`DRAWER` padrão | `DOCK`), `StudyLanguageSettings` (`pt-BR` nativo fixo, `targetLanguage: String?`), isolamento estrito de fallbacks por provedor (OpenRouter/OpenCode/Gemini/GGUF local) e anexos múltiplos N:N isolados por sessão.

---

## 2. Plano de Reversão (Rollback), Rollout & Pendências Não-Bloqueantes

1. **Rollback:**
   - Código: `git checkout e64-fechada` (reverter apenas a `E65`) ou `git checkout e55-fechada` (retornar à base consolidada `v2.7.0`).
   - Banco Room (`v15 → v17`): migrations 100% aditivas preservando tabelas e registros existentes; downgrade seguro via backup SAF v2 ou preservação do schema anterior.
2. **Estratégia de Rollout Gradual & Monitoramento (Google Play):**
   - Teste interno → produção gradual **`10% → 25% → 50% → 100%`**.
   - Monitorar Crashlytics/ANR (especialmente abertura de documentos e inferência GGUF JNI), taxa de HTTP 4xx/5xx em provedores LLM e tempo de startup.
3. **Itens Abertos Não-Bloqueantes ([`docs/05-buracos.md`](05-buracos.md)):**
   - `BUR-11`: benchmark físico ARM64 com `Qwen3-1.7B-Q6_K.gguf` (~1,56 GB) — requer smartphone físico fora deste ambiente.
   - (`BUR-16` encerrado como *Won't Fix* — mantido `AppWidgetProvider` + `RemoteViews` nativo).

---

## 2b. Publicação Play Store — pendências (relatório de análise 2026-12-12, itens PUB/S)

Itens que **dependem do usuário** (não automatizáveis pelo código):

- [ ] **Keystore de upload** (`upload-keystore.jks`, fora do repositório). Gere uma vez e guarde com backup:
  ```powershell
  keytool -genkeypair -v -keystore upload-keystore.jks -alias lexicage-upload -keyalg RSA -keysize 4096 -validity 10000
  ```
  Em `~/.gradle/gradle.properties` (nunca no repo): `RELEASE_STORE_FILE=C:/caminho/upload-keystore.jks`,
  `RELEASE_STORE_PASSWORD=…`, `RELEASE_KEY_ALIAS=lexicage-upload`, `RELEASE_KEY_PASSWORD=…`.
  O `app/build.gradle.kts` já aplica `signingConfigs.releaseConfig` automaticamente quando essas propriedades existem.
- [ ] **AAB assinado** (a Play Store exige App Bundle, não APK):
  ```powershell
  .\gradlew.bat :app:bundleRelease
  ```
  Saída: `app/build/outputs/bundle/release/app-release.aab` + `app/build/outputs/mapping/release/mapping.txt`
  (enviar o mapping para desofuscar crashes no Play Console). Validar que o R8 ofuscou:
  `apkanalyzer dex packages app-release.aab` não deve listar `com.example.ui.*` com nomes legíveis.
- [ ] **Política de privacidade pública**: hospedar `docs/privacy-policy.md` e trocar
  `PrivacyNotice.PRIVACY_POLICY_URL` (`app/src/main/java/com/example/data/privacy/PrivacyNotice.kt`).
- [ ] **Data Safety (Play Console)** — declarar: *Mensagens/Outros conteúdos do usuário* e *Áudio* (ditado) — coletados
  opcionalmente, **não compartilhados pelo desenvolvedor** mas enviados a terceiros escolhidos pelo usuário
  (provedores de IA BYOK, TTS, conectores); *Dados de uso/Diagnóstico* — opcional (Clarity opt-in); sem anúncios;
  dados cifrados em trânsito; usuário pode solicitar exclusão (botão "Apagar todos os dados").
- [x] **Botão "Reportar resposta" (Fase 6):** implementado na bolha do tutor (`ai_report_button_<msgId>`) e em Ajustes › Dados › Registro de problemas (`data_reported_replies_row`). Falta apenas marcar a declaração correspondente na Play Console.
- [x] **Baseline Profile (`D4`, Fase 6):** infraestrutura (`androidx.startup`, `profileinstaller`, módulo `:baselineprofile`) pronta e perfis gerados no emulador `Medium_Phone_API_37.0` em `app/src/release/generated/baselineProfiles/baseline-prof.txt` e `startup-prof.txt` (`21.886` regras; startup frio médio debug medido em `4884 ms`).
- [ ] **Assets de loja**: ícone 512×512, feature graphic 1024×500, ≥ 2 screenshots por formato (telefone e tablet 7"/10").
- [ ] **Classificação IARC** e **público-alvo** (13+ por IA generativa).
- [ ] **Teste em ≥ 2 aparelhos reais** (1 ARMv8.0 4 GB + 1 ARMv9 8 GB): splash/tema (A2/A3), onboarding (N1),
  inferência GGUF (SIGILL/OOM só aparecem em hardware), download 16 KB page size.
- [ ] **Decisão Sherpa-ONNX**: incluir `app/libs/sherpa-onnx*.aar` (+15–30 MB) ou ocultar a opção de voz neural offline.

Itens já cobertos pelo código nesta rodada: `ndkVersion` fixado + `-Wl,-z,max-page-size=16384` (D2), R8 real sem
keep global + logs removidos em release (S1), aviso inline de terceiros + tela de privacidade (S2), backup com senha
e sem conversas (S3), "Apagar tudo" apaga credenciais/tokens/diagnóstico/cache TTS (S7), `server.py` com TTS
autenticado e health mínimo anônimo (S8).

## 3. Portão Final de Publicação Externa (Exige Aprovação Explícita do Usuário)

- [ ] **Aprovação explícita do usuário (`"aprovado"`)** antes de taguear `v2.8.0` ou publicar externamente.
- [ ] **Push para o repositório remoto (Windows PowerShell):** `cd "C:\Users\bruno\Downloads\lexicage-ai (1)"; git push origin main --tags`.
- [ ] **Google Play Store (produção):** assinar build release com keystore de produção (`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) e validar formulário Data Safety, política de privacidade e screenshots.
