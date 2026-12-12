package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityAndTabsEndToEndTest {

    @get:Rule
    val activityRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun traverseAllMainTabsAndPrimaryFeaturesWithoutErrors() {
        activityRule.waitForIdle()

        // 1. Conversa tab (já é a aba inicial, valida clique via Drawer e controles de áudio recolhíveis)
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("drawer_history_list")
            .performScrollToNode(hasTestTag("tab_button_conversa"))
        activityRule.onNodeWithTag("tab_button_conversa").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("conversa_text_input").assertIsDisplayed()
        activityRule.onNodeWithTag("conversa_text_input").performTextInput("Buon giorno! Come stai oggi?")
        // Foco Auditivo liga/desliga pelo sheet "Ferramentas da sessão" (aberto/fechado pelo "+" do composer)
        activityRule.onNodeWithTag("chat_session_tools_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("auditory_focus_toggle").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("chat_session_tools_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("chat_session_tools_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("auditory_focus_toggle").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("chat_session_tools_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("conversa_send_button").performClick()
        activityRule.waitForIdle()

        // 2. Escrita (P13: sub-aba da Biblioteca) — Drawer -> Biblioteca -> sub-aba Escrita
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_lexico").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("biblioteca_subtab_control").assertIsDisplayed()
        activityRule.onNodeWithTag("tab_button_escrita").performClick()
        activityRule.waitForIdle()

        // 3. Plugins tab
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("drawer_plugins_expand_toggle").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_plugins").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("plugin_store_screen").assertIsDisplayed()
        activityRule.onNodeWithTag("plugin_catalog_list")
            .performScrollToNode(hasTestTag("plugin_card_storie"))
        activityRule.onNodeWithTag("button_open_plugin_storie")
            .performScrollTo()
            .performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("active_plugin_workspace_storie").assertIsDisplayed()
        activityRule.onNodeWithTag("button_close_plugin_workspace").performClick()
        activityRule.waitForIdle()

        // 4. Ajustes tab -> Inteligência Artificial -> Modelos Offline inline -> voltar
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_ajustes").performClick()
        activityRule.waitForIdle()
        // P13: Você preserva a sub-aba (vinha de Ferramentas/Plugins); seleciona a sub-aba Ajustes.
        activityRule.onNodeWithTag("voce_subtab_ajustes").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("open_native_catalog_btn").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithText("Gemma 3 1B-IT")
            .performScrollTo()
            .assertIsDisplayed()
        activityRule.onNodeWithText("Qwen3-1.7B")
            .performScrollTo()
            .assertIsDisplayed()
        activityRule.onNodeWithTag("settings_category_back_btn").performClick()
        activityRule.waitForIdle()

        // 5. Return to Léxico tab (Biblioteca abre no Léxico; a sub-aba Léxico também está acessível)
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_lexico").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("biblioteca_subtab_lexico").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("top_bar_pareto_coverage_section").assertIsDisplayed()

        // 6. Back em qualquer destino que não seja a Conversa volta para a Conversa (home)
        activityRule.runOnUiThread {
            activityRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("conversa_text_input").assertIsDisplayed()
    }
}
