# Plano de Execução da Etapa 33 (E33): Integração de Telemetria e UX com Microsoft Clarity sob Opt-in Estrito

> **Fase:** `/plan` (Ciclo PDCA E33)  
> **Status:** Aprovado (`/auto-process`)  
> **Requisitos:** `RF-64`, `RF-65`, `RNF-27`  
> **Artefato Oficial:** `com.microsoft.clarity:clarity-compose:3.10.0`

---

## 1. Visão Geral e Contexto
O Microsoft Clarity é uma ferramenta de telemetria e análise de experiência do usuário focada em mapas de calor (heatmaps), funis de conversão, cliques perdidos (*dead clicks*) e replays de interação. Para que seu uso respeite integralmente a postura de privacidade, LGPD/GDPR e a Constituição de Engenharia do LexiCage AI:
1. **Consentimento Opt-in Obrigatório:** A coleta é desativada por padrão.
2. **Mascaramento Incondicional:** As áreas de escrita manuscrita (`WritingLabScreen`), conversação/chat (`ConversaScreen`) e configurações de segredos (`AjustesScreen`) recebem `Modifier.clarityMask()`.
3. **Resiliência e Fallback:** Um gerenciador `ClarityAnalyticsManager` encapsula a API do SDK, permitindo inicialização condicional, pausa/retomada instantânea e tratamento no-op em ambientes de teste unitário/Robolectric ou compilações sem ID de projeto configurado.

---

## 2. Tabela das 5 Fronteiras

| Fronteira | Descrição no Contexto de E28 |
| :--- | :--- |
| **Leitura** | Leitura da preferência de opt-in (`clarity_opt_in_enabled`) via `SharedPreferences`. Leitura de identificador de projeto configurado via recurso de string ou fallback seguro. |
| **Tempo** | Inicialização em `MainActivity.onCreate()` de forma assíncrona/não-bloqueante; alternância em tempo de execução via `setOptInEnabled(context, boolean)` com efeito imediato (`Clarity.pause()` / `Clarity.resume()`). |
| **Estado** | Estado local em `SharedPreferences` privado do aplicativo (`lexicage_clarity_prefs`). Em memória, controle de flag booleana de inicialização para evitar inicializações duplicadas. |
| **Módulo** | Módulo `com.example.data.analytics.ClarityAnalyticsManager`. Consumido por `MainActivity.kt` (bootstrap), `AjustesScreen.kt` (UI do switch) e telas Compose com `Modifier.clarityMask()`. |
| **Ciclo** | Ciclo de vida da Activity / Processo Android. Em testes unitários JVM/Robolectric, executa em modo simulado/no-op sem dependência de janela nativa. |

---

## 3. Threat Model (STRIDE)

| Ameaça (STRIDE) | Risco Concreto | Mitigação Arquitetural |
| :--- | :--- | :--- |
| **Spoofing (Identidade)** | Associação indevida de dados de uso a contas de usuários | Clarity opera estritamente de forma anônima. Não há chamada a `setCustomUserId` com e-mails, nomes ou identificadores pessoais. |
| **Tampering (Violação de Dados)** | Interceptação ou alteração dos pacotes de telemetria | Tráfego estrito via HTTPS com TLS 1.3/1.2 (`*.clarity.ms`). `network_security_config.xml` rejeita texto claro. |
| **Repudiation (Repúdio)** | Falta de registro do consentimento do usuário | O consentimento opt-in é armazenado com timestamp e booleano em `SharedPreferences` auditável localmente. |
| **Information Disclosure (Vazamento)** | Gravação de rascunhos de textos, conversas do chat ou chaves de API nos servidores do Clarity | 1) `Modifier.clarityMask()` obrigatório nas telas `WritingLabScreen`, `ConversaScreen` e inputs de chave de `AjustesScreen`. 2) Modo Strict ativado globalmente. |
| **Denial of Service (DoS / Jank)** | Overhead de recomposição ou gargalo de CPU gravando frames Compose a 60/120 fps | SDK Clarity Compose 3.10.0 otimizado; inicialização assíncrona; desligamento total instantâneo quando `optIn = false`. |
| **Elevation of Privilege** | Exploração de classes expostas da biblioteca por outros apps | SDK opera internamente sem expor ContentProviders desprotegidos ou Activities exportadas (`exported = false`). |

---

## 4. Arquitetura da Solução

### 4.1 Gerenciador `ClarityAnalyticsManager`
Localização: `app/src/main/java/com/example/data/analytics/ClarityAnalyticsManager.kt`
- Métodos públicos:
  - `fun init(context: Context)`
  - `fun isOptInEnabled(context: Context): Boolean`
  - `fun setOptInEnabled(context: Context, enabled: Boolean)`
  - `fun isInitialized(): Boolean`
  - `fun getProjectId(context: Context): String`
  - `fun maskIfOptIn(): Modifier` (ou uso direto de `Modifier.clarityMask()`)

### 4.2 ProGuard Rules
Localização: `app/proguard-rules.pro`
- Keep rules para classes `com.microsoft.clarity.**` e exclusão de warnings indevidos durante compilação release R8.

### 4.3 Interface de Usuário em `AjustesScreen.kt`
- Card Liquid Glass: "Privacidade & Telemetria Anônima".
- Switch com `minHeight = 48.dp`, `testTag("switch_clarity_opt_in")`.
- Textos informativos claros com conformidade WCAG 2.2 AA.

---

## 5. Tarefas de Implementação (1 Commit Atômico)
1. **Dependência Gradle:** adicionar `clarity-compose` em `gradle/libs.versions.toml` e `app/build.gradle.kts`.
2. **ProGuard:** adicionar keep rules em `app/proguard-rules.pro`.
3. **Core Manager:** implementar `ClarityAnalyticsManager.kt`.
4. **UI Integration:**
   - Inicializar em `MainActivity.kt`.
   - Adicionar switch em `AjustesScreen.kt`.
   - Aplicar `Modifier.clarityMask()` em `WritingLabScreen.kt`, `ConversaScreen.kt` e campos de chave em `AjustesScreen.kt`.
5. **Testes Unitários:** implementar `ClarityAnalyticsManagerTest.kt` validando persistência, alternância e segurança contra crashes.
6. **Validação:** executar `bash scripts/check_design.sh`.
