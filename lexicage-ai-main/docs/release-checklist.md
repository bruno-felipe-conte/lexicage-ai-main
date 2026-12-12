# Checklist de Pré-Voo & Release (`/release` — LexiCage AI `v2.8.0` / `e65-fechada`)

> **Data:** 07/12/2026  
> **Versão SemVer:** `2.8.0` (`versionCode = 280`)  
> **Tag Base de Fechamento:** `e65-fechada` (`f517268`, consolidando `e56-fechada`..`e65-fechada` desde `v2.7.0` / `e55-fechada`)  
> **Versão do Banco Room:** `v17` (migrations aditivas `MIGRATION_15_16` e `MIGRATION_16_17`, schemas `16.json` e `17.json` exportados e validados)

---

## 1. Critérios de Pré-Voo (Go / No-Go)

- [x] **Design System Linter (`scripts/check_design.sh`):** `Violações atuais: 0 (baseline: 0)`, `EXIT: 0`.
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

## 3. Portão Final de Publicação Externa (Exige Aprovação Explícita do Usuário)

- [ ] **Aprovação explícita do usuário (`"aprovado"`)** antes de taguear `v2.8.0` ou publicar externamente.
- [ ] **Push para o repositório remoto (Windows PowerShell):** `cd "C:\Users\bruno\Downloads\lexicage-ai (1)"; git push origin main --tags`.
- [ ] **Google Play Store (produção):** assinar build release com keystore de produção (`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) e validar formulário Data Safety, política de privacidade e screenshots.
