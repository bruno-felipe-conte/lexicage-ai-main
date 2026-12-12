package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.AppLanguage
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun ComposeContentTestRule.assertMinTouch48dp(
    node: SemanticsNodeInteraction,
    label: String,
    checkWidth: Boolean = false
) {
    val bounds = node.getUnclippedBoundsInRoot()
    assertTrue(
        "WCAG 2.2 AA height violation on $label: ${bounds.height}",
        bounds.height >= 47.9.dp
    )
    if (checkWidth) {
        assertTrue(
            "WCAG 2.2 AA width violation on $label: ${bounds.width}",
            bounds.width >= 47.9.dp
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AdvancedSettingsFocusModeE37Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun basicSettings_showsFiveEssentialBlocksWithoutLegacyTopSubTabs() {
        composeRule.setContent {
            var llmConfig by remember { mutableStateOf(LLMConfig(provider = LLMProvider.GEMINI)) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = llmConfig,
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 3,
                    masteredCount = 1,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = {},
                    onToggleUseLocalServer = {},
                    onUpdateLlmProvider = { p -> llmConfig = llmConfig.copy(provider = p) },
                    onUpdateGeminiKey = {},
                    onSelectGeminiModel = {},
                    onRefreshGeminiModels = {},
                    onUpdateCustomLlm = { _, _, _, _ -> },
                    onUpdateOllama = { _, _ -> },
                    onExportJson = { "{}" },
                    onExportAnki = { "" },
                    onResetDatabase = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Nenhuma das 3 sub-abas legadas no topo da visao basica
        assertTrue(composeRule.onAllNodesWithText("Assistente IA").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Preferências").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ajustes_section_tier_badge").fetchSemanticsNodes().isEmpty())

        // Controles tecnicos ocultos ate entrar em Avancado
        assertTrue(composeRule.onAllNodesWithTag("btn_run_api_health_check").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("llm_providers_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("retention_card").fetchSemanticsNodes().isEmpty())

        // ADR 0038 / RF-120: Hub raiz em categorias estilo Android + entrada Avancado
        composeRule.onNodeWithTag("settings_categories_home").assertIsDisplayed()
        val sixCategories = listOf(
            "settings_category_practice",
            "settings_category_languages",
            "settings_category_appearance",
            "settings_category_voice",
            "settings_category_ai",
            "settings_category_data"
        )
        sixCategories.forEach { catTag ->
            composeRule.onNodeWithTag(catTag).performScrollTo().assertIsDisplayed()
        }

        // E60 / ADR 0050: "Avançado" foi removido da raiz de Ajustes
        assertTrue(composeRule.onAllNodesWithTag("advanced_settings_entry_btn").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ai_advanced_toggle").fetchSemanticsNodes().isEmpty())

        // Cada bloco essencial preservado em sua sub-tela focada
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_connection_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("gemini_settings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_appearance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_selector_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_languages").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_languages_manager_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_practice").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_rhythm_settings_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun basicSettings_offlineCompactCardOpensAdvancedOfflineModelsDirectly() {
        composeRule.setContent {
            var llmConfig by remember { mutableStateOf(LLMConfig(provider = LLMProvider.GEMINI)) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = llmConfig,
                    availableGeminiModels = emptyList(),
                    isFetchingModels = false,
                    consolidatedCount = 0,
                    masteredCount = 0,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = {},
                    onToggleUseLocalServer = {},
                    onUpdateLlmProvider = { p -> llmConfig = llmConfig.copy(provider = p) },
                    onUpdateGeminiKey = {},
                    onSelectGeminiModel = {},
                    onRefreshGeminiModels = {},
                    onUpdateCustomLlm = { _, _, _, _ -> },
                    onUpdateOllama = { _, _ -> },
                    onExportJson = { "{}" },
                    onExportAnki = { "" },
                    onResetDatabase = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_mode_offline_btn").performClick()
        composeRule.waitForIdle()

        // E60: Modelos offline abre inline na própria tela de Inteligência Artificial
        composeRule.onNodeWithTag("open_native_catalog_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("native_llm_catalog_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun advancedSettings_threeInternalTabsPreserveAllTechnicalControls() {
        composeRule.setContent {
            var llmConfig by remember { mutableStateOf(LLMConfig(provider = LLMProvider.GEMINI)) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = llmConfig,
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 4,
                    masteredCount = 2,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = {},
                    onToggleUseLocalServer = {},
                    onUpdateLlmProvider = { p -> llmConfig = llmConfig.copy(provider = p) },
                    onUpdateGeminiKey = {},
                    onSelectGeminiModel = {},
                    onRefreshGeminiModels = {},
                    onUpdateCustomLlm = { _, _, _, _ -> },
                    onUpdateOllama = { _, _ -> },
                    onExportJson = { "{}" },
                    onExportAnki = { "" },
                    onResetDatabase = {}
                )
            }
        }
        composeRule.waitForIdle()

        // IA em tela única
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_test_connection_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ai_more_options_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_allow_cloud_fallback_native").performScrollTo().assertIsDisplayed()
        // P14: "Resposta em 2 fases" saiu de IA e foi para Dados > Diagnóstico (com aviso).
        assertTrue(composeRule.onAllNodesWithTag("switch_two_phase_streaming").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("open_native_catalog_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("native_llm_catalog_card").performScrollTo().assertIsDisplayed()

        // Dados consolidados
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_data").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("data_export_unified_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("data_privacy_retention_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_clarity_opt_in").performScrollTo().assertIsDisplayed()

        // Diagnóstico: toggle técnico de 2 fases com aviso
        composeRule.onNodeWithTag("data_diagnostics_log_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_two_phase_streaming").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("two_phase_streaming_warning").performScrollTo().assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityAdvancedFocusModeE37Test {

    @get:Rule
    val activityRule = createAndroidComposeRule<MainActivity>()

    @org.junit.Before
    fun enableDockForRegressionTest() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        com.example.data.UiPreferencesRepository.saveNavStyle(ctx, com.example.data.NavStyle.DOCK)
    }

    @org.junit.After
    fun restoreDefaultDrawer() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        com.example.data.UiPreferencesRepository.saveNavStyle(ctx, com.example.data.NavStyle.DRAWER)
    }

    @Test
    fun enteringAdvanced_hidesTopBarAndAllBottomTabs_andBackRestoresEverything() {
        activityRule.waitForIdle()

        activityRule.onNodeWithTag("lexi_bottom_dock_container").assertDoesNotExist()
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_ajustes").performClick()
        activityRule.waitForIdle()

        activityRule.onNodeWithTag("lexi_top_bar_container").assertIsDisplayed()
        activityRule.onNodeWithTag("settings_categories_home").assertIsDisplayed()

        // Entra em uma categoria de Ajustes e volta pelo botão da barra e BackHandler
        activityRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("settings_category_back_btn").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("settings_categories_home").assertIsDisplayed()

        activityRule.onNodeWithTag("settings_category_data").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.runOnUiThread {
            activityRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("settings_categories_home").assertIsDisplayed()
    }
}
