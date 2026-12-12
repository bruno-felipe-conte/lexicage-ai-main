# 08 — Segurança e Infraestrutura

> **Referências cruzadas:** [06_ARQUITETURA_TECNICA.md](06_ARQUITETURA_TECNICA.md) · [10_DIAGNOSTICO_ATUAL.md](10_DIAGNOSTICO_ATUAL.md)

---

## 1. Segurança no Aplicativo Android

### Controles Implementados
- **Bloqueio de Tráfego em Texto Claro:** `android:usesCleartextTraffic="false"` no `AndroidManifest.xml:17`, validado automaticamente em `ModelStabilityAndSecurityTest.kt`.
- **Validação HTTPS em Webhooks:** `AnkiNotionConnectorWorkspace.kt` exige prefixo `https://` antes de disparar webhooks para o Notion (`AGENTS.md`, `CHANGELOG.md`).
- **Prevenção contra Injeção de Vereditos da IA:** `TutorTurnParser.kt:132` rejeita qualquer veredito retornado pela LLM cujo lema não esteja na lista `candidateLemmasSent` computada localmente pelo `UsageEvaluator`.
- **Proteção R8/ProGuard:** `app/proguard-rules.pro` preserva entidades `@Entity`, `@Dao`, `@Immutable`, `@Stable` e métodos `native`.
- **Segredos de Build:** `secrets-gradle-plugin` injeta `.env` em `BuildConfig`, com `.env` e `.env-*` protegidos no `.gitignore` (`docs/05-buracos.md` BUR-05).

### Vulnerabilidades e Fragilidades Identificadas no Código
1. **Armazenamento de Chaves em Texto Claro (`SharedPreferences`):** `gemini_api_key`, `custom_api_key` e `hf_token` são salvos em `SharedPreferences` sem `EncryptedSharedPreferences` / Android Keystore (`BaseViewModel.kt:75-127`, `NativeLlmManager.kt:31,106`).
2. **Chave Gemini na URL Query String:** `LLMManager.kt:52, 223, 651` passa `?key=$apiKey` na query string da URL (padrão suportado pela API Gemini, mas sujeito a logs de proxy/OkHttp se `logging-interceptor` estiver em nível detalhado).
3. **Backup de Dados Habilitado:** `AndroidManifest.xml:9-11` mantém `android:allowBackup="true"`, podendo incluir bancos Room/SharedPreferences em backups se não filtrados em `backup_rules.xml`.
4. **Build de Release Assinado com `debugConfig`:** `app/build.gradle.kts:32-39` assina `release` com `debug.keystore` (`isMinifyEnabled = false`), inadequado para distribuição em produção na Play Store.
5. **Backend Python (`server.py`) Sem Autenticação e CORS Aberto:** `allow_origins=["*"]` sem token/auth (`server.py:29-35`).

---

## 2. Infraestrutura, Ambientes, CI/CD e Testes

- **Ambiente de Build:** Gradle Wrapper + JDK 17 (`/home/bruno/.tools/jdk-17` neste ambiente), `gradle.properties` configurado.
- **Execução / Validação Local:**
  - Suíte unitária e Robolectric E2E: **81 testes em `testDebugUnitTest`** (`./gradlew testDebugUnitTest`), executada e aprovada na tag `e6-fechada`.
  - Linter de Design System: `scripts/check_design.sh` (`0` violações).
  - Pipeline de renderização visual headless (WSL2): Stitch CLI (`scratch/build_*_renders.js`), gerando screenshots de verificação sem AVD.
- **Ausências de Infraestrutura:** Não há workflows de CI/CD configurados no repositório (`.github/workflows/` inexistente), nem monitoramento remoto/crashlytics, nem containerização Docker para `server.py`.
