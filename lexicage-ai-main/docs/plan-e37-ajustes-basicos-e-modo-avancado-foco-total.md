# Plano de Arquitetura — Etapa 37 (`E37`): Ajustes Básicos Limpos & Modo Avançado em Foco Total

> **Fase:** `/plan` (Ciclo PDCA E37)  
> **Dependência Anterior:** `e36-fechada` (`83457af`) · `docs/goal.md` aprovado  
> **Requisitos Cobertos:** `RF-66`, `RF-67`, `RNF-28`  
> **ADR:** [0028-ajustes-basicos-e-modo-avancado-foco-total.md](adr/0028-ajustes-basicos-e-modo-avancado-foco-total.md)  
> **Status:** ✅ Concluído e Implementado (`e37-fechada`)

---

## 1. Stack Confirmada (Zero Novas Dependências / Zero Migrations Room)

Versões reais verificadas em `gradle/libs.versions.toml` (nenhuma dependência externa nova):
- Kotlin `2.2.10` · AGP `9.1.1` · AndroidX Activity Compose `1.10.1` (`BackHandler`, `enableEdgeToEdge`)
- Jetpack Compose BOM `2024.09.00` (Material 3, `Icons.AutoMirrored.Filled.ArrowBack`, `rememberSaveable`, `statusBarsPadding`, `navigationBarsPadding`)
- Room `2.7.0` (**zero alterações de schema — sem migration**)
- Microsoft Clarity Compose `3.10.0` (`lexiClarityMask()` preservado nos campos de credenciais)

---

## 2. Arquitetura, Fluxo de Navegação & Fronteiras

```mermaid
flowchart TD
    Main["MainActivity / LexiCageApp<br/>state: isAdvancedSettingsFullscreen, advancedSection"]
    Chrome["App Chrome<br/>LexiTopBar + import_ui_state_banner + LexiGlassBottomDock (5 abas)"]
    Chat["ConversaScreen<br/>onOpenAiSettings (contextual)"]
    Basic["AjustesScreen -> BasicSettingsContent<br/>5 blocos essenciais (sem 3 sub-abas no topo)"]
    Adv["AdvancedSettingsScreen (Foco Total)<br/>Topo: seta ← (48dp) + 'Avançado' | Chrome 100% oculto"]
    S0["Seção 0: IA & Provedores<br/>Diagnóstico 1-clique, 4 provedores, Custom, Ollama, 2-fases"]
    S1["Seção 1: Modelos Offline<br/>Token HF (mascarado) + NativeLlmCatalogCard"]
    S2["Seção 2: Dados & Diagnóstico<br/>Clarity, Retenção/Export/Cache, Pareto, DiagnosticsCenter, Reset"]

    Main -->|"hideAppChrome == false"| Chrome
    Main -->|"activeTab == 3 && !isAdvancedFullscreen"| Basic
    Main -->|"isAdvancedFullscreen == true (hideAppChrome == true)"| Adv
    Chat -->|"GEMINI -> Básico; CUSTOM/OLLAMA -> Avançado(S0)"| Main
    Basic -->|"Toque em Avançado / Gerenciar Provedor / Gerenciar Offline"| Main
    Adv -->|"Seta ← ou BackHandler"| Main
    Adv --> S0
    Adv --> S1
    Adv --> S2
```

### 2.1 Contrato Público e Slot de Extensão
1. **Enum estável (`@Immutable`) em `com.example.ui` (`AjustesScreen.kt`):**
   ```kotlin
   @Immutable
   enum class AdvancedSettingsSection(val tabIndex: Int) {
       AI_PROVIDERS(0),
       OFFLINE_MODELS(1),
       DATA_DIAGNOSTICS(2)
   }
   ```
   *(Preserva `AjustesTabTier` e `ajustesTierFor(tabIndex: Int)` intactos para retrocompatibilidade com `OnboardingAndSettingsTierE19Test`.)*
2. **Estado elevado & exclusão mútua em `MainActivity.kt`:**
   - `var isAdvancedSettingsFullscreen by rememberSaveable { mutableStateOf(false) }`
   - `var advancedSettingsSectionName by rememberSaveable { mutableStateOf(AdvancedSettingsSection.AI_PROVIDERS.name) }`
   - Helper/slot `openAdvancedSettings(section: AdvancedSettingsSection)`: define `activeTab = 3`, fecha `activePluginWorkspaceId` se aberto, define a seção e ativa `isAdvancedSettingsFullscreen = true`.
   - `val hideAppChrome = activePluginWorkspaceId != null || isAdvancedSettingsFullscreen`
   - Condições de renderização em `MainActivity.kt`:
     - `LexiTopBar`: `if (!hideAppChrome)`
     - `import_ui_state_banner`: `if (!hideAppChrome)`
     - `LexiGlassBottomDock`: `if (!hideAppChrome && !isImeVisible)`
     - Conteúdo central: se `activePluginWorkspaceId != null` mostra `ActivePluginWorkspaceModal`; senão, se `isAdvancedSettingsFullscreen` mostra `AjustesScreen(..., isAdvancedFullscreen = true, ...)` ocupando `100%` da área (com `statusBarsPadding()` + `navigationBarsPadding()` no modo foco total); senão mostra `AnimatedContent(targetState = uiState.activeTab)`.
   - `BackHandler` com prioridade determinística:
     ```kotlin
     BackHandler(enabled = activePluginWorkspaceId != null || isAdvancedSettingsFullscreen || uiState.activeTab != 1) {
         when {
             activePluginWorkspaceId != null -> viewModel.pluginManager.closePluginWorkspace()
             isAdvancedSettingsFullscreen -> isAdvancedSettingsFullscreen = false
             else -> viewModel.setActiveTab(1)
         }
     }
     ```
   - `onOpenAiSettings` no `ConversaScreen` (`PENDENTE-04 = A`):
     - Se `llmConfig.provider == LLMProvider.CUSTOM_API || llmConfig.provider == LLMProvider.OLLAMA`: chama `openAdvancedSettings(AdvancedSettingsSection.AI_PROVIDERS)`.
     - Caso contrário (`GEMINI` ou `NATIVE`): fecha fullscreen (`isAdvancedSettingsFullscreen = false`) e abre aba `3` (Ajustes Básicos, onde Gemini e card compacto Offline estão imediatamente no topo).
3. **Modo Dual em `AjustesScreen(...)` (hospedado vs. standalone em testes):**
   - Novos parâmetros opcionais com default retrocompatível:
     - `isAdvancedFullscreen: Boolean? = null`
     - `advancedSection: AdvancedSettingsSection = AdvancedSettingsSection.AI_PROVIDERS`
     - `onOpenAdvancedSettings: ((AdvancedSettingsSection) -> Unit)? = null`
     - `onCloseAdvancedSettings: (() -> Unit)? = null`
     - `onSelectAdvancedSection: ((AdvancedSettingsSection) -> Unit)? = null`
   - Quando `isAdvancedFullscreen == null` (ex.: testes Compose que chamam `AjustesScreen(...)` isoladamente), o composable gerencia internamente `localAdvancedFullscreen` e `localAdvancedSection` via `rememberSaveable` (incluindo `BackHandler` local). Assim, 100% da navegação Básico ↔ Avançado funciona tanto na `MainActivity` quanto isoladamente.
4. **Decomposição modular (`com.example.ui.ajustes.AdvancedSettingsScreen.kt`):**
   - Extraímos `AdvancedSettingsScreen(...)` e as 3 seções internas (`AiProvidersAdvancedSection`, `OfflineModelsAdvancedSection`, `DataDiagnosticsAdvancedSection`) para `app/src/main/java/com/example/ui/ajustes/AdvancedSettingsScreen.kt`, mantendo `AjustesScreen.kt` limpo e coeso com `BasicSettingsContent` e `ResetDataDialog`.

---

## 3. Mapa Completo de Controles & Preservação de `testTag`s (100% preservados)

### A. Tela Básica (`BasicSettingsContent`)
| Ordem | Bloco | Controles | `testTag`s |
| :---: | :--- | :--- | :--- |
| 1 | Conexão IA Essencial | Status em 1 linha + `☁️ Nuvem (Gemini)` / `📱 Offline (Local)` + card contextual (`Gemini`: chave mascarada + Conectar e Testar + banners; `Custom/Ollama`: resumo compacto + `"Gerenciar em Avançado"`; `Offline`: resumo compacto + `"Gerenciar Modelos Offline"`) | `ai_connection_status_card`, `ai_mode_cloud_btn`, `ai_mode_offline_btn`, `gemini_settings_card`, `gemini_api_key_field`, `save_gemini_key_btn`, `gemini_connection_ok_banner`, `gemini_connection_error_banner`, `active_custom_provider_card`, `open_advanced_provider_btn`, `native_llm_card`, `open_native_catalog_btn` |
| 2 | Aparência (6 Temas) | Grade 2×3 (3 claros + 3 escuros) | `theme_selector_card` |
| 3 | Idioma da Interface | `🇧🇷 Português` / `🇮🇹 Italiano` | `ui_language_selector_card`, `ui_lang_btn_pt`, `ui_lang_btn_it` |
| 4 | Ritmo Semanal & Lembrete | Meta diária (`3`, `5`, `10`) + switch lembrete | `study_rhythm_settings_card`, `daily_goal_chip_3`, `daily_goal_chip_5`, `daily_goal_chip_10`, `switch_daily_reminder_enabled` |
| 5 | Entrada "Avançado" | Superfície clicável `heightIn(min = 56.dp)` com título `"Avançado"`, subtítulo de 1 linha e ícone `>` | `advanced_settings_entry_btn` (na `Surface` externa clicável) + `ai_advanced_toggle` (na `Row` interna `fillMaxWidth().heightIn(min = 56.dp)`, preservando compatibilidade com todos os seletores existentes) |

### B. Modo Avançado em Foco Total (`AdvancedSettingsScreen`)
| Zona | Bloco | Controles | `testTag`s |
| :--- | :--- | :--- | :--- |
| **Topo fixo** | Barra minimalista | Seta `←` (`48×48dp`, `contentDescription = "Voltar"`) + título `"Avançado"` (zero outros botões) | `advanced_settings_top_bar`, `advanced_settings_back_btn` |
| **Seletor interno** | 3 abas internas compactas | `☁️ IA & Provedores` · `📱 Modelos Offline` · `🗄️ Dados & Diagnóstico` | `ajustes_segment_0`, `ajustes_segment_1`, `ajustes_segment_2` |
| **Seção 0 (`AI_PROVIDERS`)** | Diagnóstico + Provedores + 2-Fases | Sonda 1-clique + veredito; 4 provedores (`Gemini` seletor/refresh, `Custom API` presets + links + URL/key/model/fetch, `Ollama` URL/model/switch, `Native` fallback switch + link catálogo); toggle 2-fases | `btn_run_api_health_check`, `api_health_verdict_card`, `llm_providers_card`, `refresh_gemini_models_btn`, `custom_api_card`, `open_opencode_console_btn`, `open_openrouter_keys_btn`, `open_huggingface_tokens_btn`, `custom_api_base_url_input`, `custom_api_key_input`, `custom_api_model_input`, `btn_fetch_custom_models`, `ollama_card`, `switch_ollama_enabled`, `switch_allow_cloud_fallback_native`, `switch_two_phase_streaming` |
| **Seção 1 (`OFFLINE_MODELS`)** | Token HF + Catálogo GGUF/LiteRT-LM | Campo mascarado Token HF + Salvar + Gerar + `NativeLlmCatalogCard` | `hf_token_quick_input`, `save_hf_token_quick_btn`, `open_hf_token_quick_btn` + tags internos de `NativeLlmCatalogCard` |
| **Seção 2 (`DATA_DIAGNOSTICS`)** | Privacidade + Dados + Diagnóstico + Reset | Sub-toggle `Exportar & Cache` (`dados_sub_segment_0`) / `Cobertura Pareto` (`dados_sub_segment_1`); `clarity_privacy_settings_card`; `retention_card` (Anki, JSON, Cache Room); `DiagnosticsCenterSection`; `"Resetar Banco de Dados"` + modal de confirmação | `dados_sub_segment_0`, `dados_sub_segment_1`, `clarity_privacy_settings_card`, `switch_clarity_opt_in`, `retention_card`, `confirm_reset_srs_btn`, `confirm_wipe_all_data_btn`, `cancel_reset_dialog_btn` |

---

## 4. Tabela das 5 Fronteiras

| Fronteira | Definição na Etapa 37 |
| :--- | :--- |
| **Leitura** | Leitura reativa de `uiState`, `llmConfig`, `studyRhythm`, `geminiConnectionState`, `nativeLlmManager` (`activeModelId`, `installStates`, `hfToken`), `cacheManager` e `ClarityAnalyticsManager.isOptInEnabled(context)` — zero novas leituras de disco/rede. |
| **Tempo** | Alternância síncrona e imediata de `isAdvancedSettingsFullscreen` e `advancedSection` na main thread Compose; sonda `ApiHealthDiagnostic.runDiagnostic` segue assíncrona no `CoroutineScope` local dentro de `AdvancedSettingsScreen`. |
| **Estado** | `isAdvancedSettingsFullscreen` e `advancedSettingsSectionName` persistidos em `rememberSaveable` (sobrevivem a rotação e troca de tema/idioma); zero alteração em `SharedPreferences` ou Room. |
| **Módulo** | `MainActivity.kt` (shell/chrome + `BackHandler`) → `AjustesScreen.kt` (`BasicSettingsContent` + fachada pública) → `com.example.ui.ajustes.AdvancedSettingsScreen.kt` (foco total). Invariantes de `LLMManager`/`LlmBackendArchitecture`/`ApiHealthDiagnostic` intocados. |
| **Ciclo** | Abertura do Modo Avançado oculta chrome; fechamento via seta `←` ou `BackHandler` restaura `BasicSettingsContent` e chrome; troca de aba limpa estado fullscreen; diálogo `showResetDialog` fecha de forma isolada antes de sair do Avançado. |

---

## 5. Delta STRIDE & MASVS (resumo para `docs/threat-model.md`)

- **Information Disclosure (`MASVS-STORAGE-1`):** `lexiClarityMask()` e `PasswordVisualTransformation()` mantidos integralmente em `gemini_api_key_field`, `custom_api_key_input` e `hf_token_quick_input` após a realocação entre Básico e Avançado.
- **Repudiation / Ação Destrutiva:** `"Resetar Banco de Dados"` isolado em `Avançado > Dados & Diagnóstico` mantendo o diálogo modal de dupla opção (`confirm_reset_srs_btn` vs. `confirm_wipe_all_data_btn` + `cancel_reset_dialog_btn`), reduzindo risco de toque acidental na tela cotidiana.
- **Denial of Service / Navigation Trap:** `BackHandler` + botão fixo `←` (`≥ 48×48dp`, fora da área rolável) garantem saída garantida do modo foco total em qualquer estado ou orientação de tela, sem bloqueio por teclado (`imeOverlapDp`) nem colisão com `ActivePluginWorkspaceModal`.
- **Network Security (`MASVS-NETWORK-1`):** zero alterações em endpoints/TLS; validação `https://` e `usesCleartextTraffic="false"` preservados.

---

## 6. Nós Afetados & Estratégia de Testes

> **Nota sobre `docs/MAPA.md`:** verificado no repositório que `docs/MAPA.md` e `scripts/verificar-mapa.js` não existem neste projeto; o inventário completo dos nós afetados fica documentado abaixo.

- **Arquivos de Produção Afetados:**
  1. `app/src/main/java/com/example/MainActivity.kt` (hoisting de `isAdvancedSettingsFullscreen`, `hideAppChrome`, `BackHandler`, `onOpenAiSettings` contextual).
  2. `app/src/main/java/com/example/ui/AjustesScreen.kt` (`AdvancedSettingsSection`, `BasicSettingsContent`, remoção das 3 sub-abas do topo, card Offline compacto, entrada `"Avançado"`, fachada dual-mode).
  3. `app/src/main/java/com/example/ui/ajustes/AdvancedSettingsScreen.kt` *(novo)* (topo minimalista `←` + `"Avançado"`, 3 abas internas compactas, 3 seções técnicas extraídas).
- **Nova Suíte Dedicada (`RF-66`, `RF-67`, `RNF-28`):**
  - `app/src/test/java/com/example/AdvancedSettingsFocusModeE37Test.kt`:
    1. Tela Básica exibe os 5 blocos essenciais (`ai_connection_status_card`, `theme_selector_card`, `ui_language_selector_card`, `study_rhythm_settings_card`, `advanced_settings_entry_btn`) e **não** exibe as antigas sub-abas `"Preferências"`/`"Dados"` no topo.
    2. Card Offline compacto no Básico exibe `"Gerenciar Modelos Offline"` (`open_native_catalog_btn`) e abre direto `Avançado > Modelos Offline` (com `hf_token_quick_input` e catálogo visíveis).
    3. Ao tocar em `"Avançado"` dentro da `MainActivity`, `LexiTopBar`, `import_ui_state_banner` e `LexiGlassBottomDock` (`tab_conversa`, `tab_ajustes`, etc.) **desaparecem completamente** (`assertDoesNotExist()`), exibindo `advanced_settings_top_bar` com `advanced_settings_back_btn` ($\ge 48\times 48\,\text{dp}$) + título `"Avançado"`.
    4. Toque em `advanced_settings_back_btn` **e** evento de sistema `onBackPressedDispatcher.onBackPressed()` fecham o Modo Avançado e restauram `LexiTopBar` + `LexiGlassBottomDock` + Ajustes Básicos.
    5. As 3 abas internas do Avançado (`ajustes_segment_0`, `ajustes_segment_1`, `ajustes_segment_2`) expõem 100% dos controles técnicos (`btn_run_api_health_check`, `llm_providers_card`, `hf_token_quick_input`, `clarity_privacy_settings_card`, `retention_card`, diálogo de reset).
- **7 Suítes Compose Legadas a Alinhar sob `ADR 0028` (sem relaxar asserções funcionais):**
  1. `AccessibilityAndThemesE2ETest.kt` — validar alvos $\ge 48\,\text{dp}$ nos 5 blocos do Básico e dentro das 3 abas internas do Avançado (incluindo `advanced_settings_back_btn` e `advanced_settings_entry_btn`).
  2. `LiquidGlassHarmonizationE2ETest.kt` — navegar no Básico (`theme_selector_card`, `ui_language_selector_card`) → tocar em `"Avançado"` → validar `ajustes_segment_0`, `ajustes_segment_1` e `ajustes_segment_2` (`retention_card`, reset, Pareto `dados_sub_segment_1`).
  3. `LlmAndUiPolishTest.kt` — atualizar `ajustesScreen_rendersAllThreeTabsWithoutClippingAt360dp` para validar a Tela Básica + as 3 seções internas do Modo Avançado em `360dp` sem clipping.
  4. `MainActivityAndTabsEndToEndTest.kt` — navegar na aba Ajustes → tocar em `ai_advanced_toggle` → `ajustes_segment_1` (sem depender da aba `"Assistente IA"` no topo).
  5. `StabilizationI07Test.kt` — abrir `ai_advanced_toggle` → `ajustes_segment_2` → testar o diálogo de reset (`confirm_reset_srs_btn` / `confirm_wipe_all_data_btn`).
  6. `UxReorganizationI06Test.kt` — validar `ui_language_selector_card` direto na Tela Básica (sem precisar clicar em `"Preferências"`).
  7. `ConversaAndProviderSelectE23Test.kt` — verificar se já passa diretamente via `ai_advanced_toggle` (ajustar apenas se necessário).
  *(Obs.: `OnboardingAndSettingsTierE19Test.kt` permanece 100% intacto porque `AjustesTabTier`/`ajustesTierFor` são preservados!)*

---

## 7. Task List (Ordem de Dependência — 1 Commit por Fatia)

| # | Tarefa (máx. 1 commit) | Arquivos | Critério de Aceite Verificável |
| :---: | :--- | :--- | :--- |
| **T1** | Extrair `AdvancedSettingsScreen.kt` (topo minimalista `←` + `"Avançado"`, 3 abas internas compactas e todas as seções técnicas com 100% dos `testTag`s + `lexiClarityMask()`) | `app/src/main/java/com/example/ui/ajustes/AdvancedSettingsScreen.kt` | `:app:compileDebugKotlin` verde + `scripts/check_design.sh` = `0` |
| **T2** | Refatorar `AjustesScreen.kt` para `BasicSettingsContent` (5 blocos limpos, sem 3 sub-abas no topo, card Offline compacto, entrada `"Avançado"` com `advanced_settings_entry_btn`/`ai_advanced_toggle`, modo dual hoisted/standalone) | `app/src/main/java/com/example/ui/AjustesScreen.kt` | `:app:compileDebugKotlin` verde + `scripts/check_design.sh` = `0` |
| **T3** | Integrar estado elevado em `MainActivity.kt` (`isAdvancedSettingsFullscreen`, `advancedSettingsSection`, `hideAppChrome` ocultando TopBar/Banner/BottomDock, `BackHandler` e `onOpenAiSettings` contextual) | `app/src/main/java/com/example/MainActivity.kt` | `:app:compileDebugKotlin` verde + `scripts/check_design.sh` = `0` |
| **T4** | Criar `AdvancedSettingsFocusModeE37Test.kt` + alinhar as suítes Compose legadas sob `ADR 0028` | `app/src/test/java/com/example/AdvancedSettingsFocusModeE37Test.kt` + suítes listadas | `./gradlew :app:testDebugUnitTest` 100% verde (`FAIL=0, ERR=0`) |
| **T5** | Verificação `/check` (APK debug + validação visual real no emulador `Medium_Phone_API_37.0` com screenshots Básico vs. Avançado em Foco Total + retorno `←`/`Back`) e fechamento `/act` (`01-requisitos.md`, `04-registro-pdca.md`, `05-buracos.md`, tag `e37-fechada`) | `docs/*`, artefatos de screenshot, tag `e37-fechada` | `check_design.sh` = `0`, `testDebugUnitTest` 100% verde, APK gerado, screenshots validados e tag `e37-fechada` criada |
