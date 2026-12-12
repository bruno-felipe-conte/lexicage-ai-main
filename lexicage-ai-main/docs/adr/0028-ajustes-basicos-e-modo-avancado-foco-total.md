# ADR 0028 — Ajustes Básicos Limpos & Modo Avançado em Foco Total

- **Status:** Aceito e Implementado (Etapa 37 — `e37-fechada`)
- **Data:** 27/11/2026
- **Decisores:** Equipe LexiCage AI
- **Atualiza:** [ADR 0018](0018-onboarding-relampago-60s-e-hierarquia-ajustes.md)

## Contexto

O ADR 0018 introduziu a classificação lógica `AjustesTabTier` sobre as 3 sub-abas superiores de `AjustesScreen.kt` (`Assistente IA`, `Preferências`, `Dados`), que hoje totaliza `2.658` linhas. Na prática, o usuário cotidiano ainda encontrava uma barra de 3 sub-abas no topo, sub-segmentos aninhados e controles técnicos (diagnóstico 1-clique, seleção de 4 provedores, endpoints customizados, Ollama, catálogo GGUF, Token Hugging Face, telemetria Clarity, cache Room, Pareto e reset) dividindo o mesmo espaço com `LexiTopBar` e `LexiGlassBottomDock` (5 abas do app).

## Decisão

1. **Aba Ajustes = Visão Básica Limpa (`BasicSettingsContent`):** remover a barra superior de 3 sub-abas da aba Ajustes e apresentar um fluxo vertical calmo com exatamente **5 blocos**:
   1. **Conexão IA Essencial** (`ai_connection_status_card` com status + alternância `☁️ Nuvem (Gemini)` / `📱 Offline (Local)` + card contextual: `gemini_settings_card` quando Gemini; `active_custom_provider_card` compacto quando Custom/Ollama; `native_llm_card` compacto de 2 linhas com botão `"Gerenciar Modelos Offline"` quando Offline).
   2. **Aparência (6 Temas)** (`theme_selector_card`).
   3. **Idioma da Interface** (`ui_language_selector_card`).
   4. **Ritmo Semanal & Lembrete Gentil** (`study_rhythm_settings_card`).
   5. **Entrada "Avançado"** (`advanced_settings_entry_btn` / `ai_advanced_toggle`, altura $\ge 56\,\text{dp}$).
2. **Tela "Avançado" = Modo Foco Total (`AdvancedSettingsScreen`):** ao acionar `"Avançado"` (ou um atalho contextual), o estado `isAdvancedSettingsFullscreen` elevado em `MainActivity.kt` ativa `hideAppChrome = activePluginWorkspaceId != null || isAdvancedSettingsFullscreen`, ocultando integralmente `LexiTopBar`, `import_ui_state_banner` e `LexiGlassBottomDock` (todas as 5 abas inferiores).
   - **Topo fixo minimalista (`advanced_settings_top_bar`):** apenas seta `←` (`Icons.AutoMirrored.Filled.ArrowBack`, `advanced_settings_back_btn`, alvo WCAG 2.2 AA $\ge 48\times 48\,\text{dp}$) + título discreto `"Avançado"`, zero ações extras, além de `BackHandler` retornando aos Ajustes Básicos.
   - **3 abas internas compactas (`AdvancedSettingsSection`):** `IA & Provedores` (`ajustes_segment_0`), `Modelos Offline` (`ajustes_segment_1`) e `Dados & Diagnóstico` (`ajustes_segment_2`), preservando 100% dos controles técnicos e `testTag`s existentes.
3. **Modularização & Retrocompatibilidade de Contratos:** extrair `AdvancedSettingsScreen.kt` em `com.example.ui.ajustes`, manter `AjustesTabTier` e `ajustesTierFor(...)` intactos para compatibilidade com `OnboardingAndSettingsTierE19Test`, e permitir que `AjustesScreen(...)` opere tanto em modo elevado (hospedado por `MainActivity.kt`) quanto em modo autônomo (testes Compose isolados com `isAdvancedFullscreen = null`).
4. **Atualização controlada de testes legados:** as suítes Compose que antes clicavam nas abas `"Preferências"` / `"Dados"` no topo da tela de Ajustes serão atualizadas sob este ADR para navegar pelo novo fluxo Básico → Avançado sem relaxar nenhuma asserção funcional.

## Consequências

- **Positivas:** interface cotidiana drasticamente mais limpa; foco total sem distrações ao configurar provedores/modelos/dados; 100% dos controles técnicos e `testTag`s preservados; slot extensível `onOpenAdvancedSettings(section)` pronto para futuras etapas.
- **Trade-offs:** configurações técnicas como diagnóstico 1-clique, Clarity, exportação e reset passam a exigir 1 toque adicional em `"Avançado"`; 7 suítes Compose legadas de navegação de Ajustes precisam ser alinhadas ao novo fluxo.
