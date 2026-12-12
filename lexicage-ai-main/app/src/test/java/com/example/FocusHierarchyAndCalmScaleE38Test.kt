package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.AppLanguage
import com.example.data.local.Documento
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.theme.LexiDesignTokens
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class FocusHierarchyAndCalmScaleE38Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun designTokens_calmScaleSeparatedFromTouchTargetMin48dp() {
        val tokens = LexiDesignTokens()
        assertEquals(32.dp, tokens.visualChipHeight)
        assertEquals(36.dp, tokens.visualSecondaryControlHeight)
        assertEquals(42.dp, tokens.visualPrimaryCtaHeight)
        assertEquals(48.dp, tokens.dockVisualHeight)
        assertEquals(48.dp, tokens.touchTargetMin)
        assertTrue(tokens.touchTargetMin > tokens.visualPrimaryCtaHeight)
        assertTrue(tokens.visualPrimaryCtaHeight > tokens.visualSecondaryControlHeight)
        assertTrue(tokens.visualSecondaryControlHeight > tokens.visualChipHeight)
    }

    @Test
    fun actionButtonEmphases_andSegmentedControl_maintain48dpHitbox() {
        var clicks = 0
        composeRule.setContent {
            var seg by remember { mutableIntStateOf(0) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LexiActionButton(
                        text = "Primário",
                        onClick = { clicks++ },
                        theme = ThemeConfig.Default,
                        emphasis = ActionEmphasis.PRIMARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("e38_btn_primary")
                    )
                    LexiActionButton(
                        text = "Secundário",
                        onClick = { clicks++ },
                        theme = ThemeConfig.Default,
                        emphasis = ActionEmphasis.SECONDARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("e38_btn_secondary")
                    )
                    LexiActionButton(
                        text = "Fantasma",
                        onClick = { clicks++ },
                        theme = ThemeConfig.Default,
                        emphasis = ActionEmphasis.GHOST,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("e38_btn_ghost")
                    )
                    LexiSegmentedControl(
                        items = listOf("Lista" to "e38_seg_0", "Palácio" to "e38_seg_1"),
                        selectedIndex = seg,
                        onSelect = { seg = it },
                        theme = ThemeConfig.Default
                    )
                }
            }
        }
        composeRule.waitForIdle()

        listOf("e38_btn_primary", "e38_btn_secondary", "e38_btn_ghost", "e38_seg_0", "e38_seg_1").forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue("$tag height=${bounds.height} < 48dp", bounds.height >= 47.9.dp)
        }

        composeRule.onNodeWithTag("e38_btn_primary").performClick()
        composeRule.onNodeWithTag("e38_btn_secondary").performClick()
        composeRule.onNodeWithTag("e38_btn_ghost").performClick()
        assertEquals(3, clicks)
    }

    @Test
    fun conversaScreen_compactHeaderBarFitsSingleRowAnd48dpHitboxAt360dp() {
        composeRule.setContent {
            var rate by remember { mutableStateOf(1.0f) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    ConversaScreen(
                        dailySlots = emptyList(),
                        messages = emptyList(),
                        isListening = false,
                        isHandsFree = false,
                        speechRate = rate,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onSpeechRateChange = { rate = it },
                        onToggleHandsFree = {},
                        onToggleListening = {},
                        onSendMessage = {},
                        onSpeakText = {},
                        onAskHint = {},
                        activeDocument = Documento(
                            id = "doc_e38",
                            nome = "Divina Commedia Canto I",
                            totalPalavras = 7,
                            idiomaDetectado = "it",
                            textoOriginal = "Nel mezzo del cammin di nostra vita"
                        ),
                        activeSessionTargetLanguage = "it",
                        aiProviderLabel = "OpenRouter",
                        isAiConfigured = true
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val headerBounds = composeRule.onNodeWithTag("chat_compact_header_bar").getUnclippedBoundsInRoot()
        assertTrue(
            "Compact chat header height=${headerBounds.height} exceeded 56dp",
            headerBounds.height <= 56.dp
        )

        val tags = listOf(
            "chat_doc_language_chip",
            "chat_word_count_pill",
            "chat_audio_controls_toggle"
        )
        val tops = tags.map { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            val b = node.getUnclippedBoundsInRoot()
            assertTrue("$tag height=${b.height} < 48dp", b.height >= 47.9.dp)
            assertTrue("$tag clipped right=${b.right} > 361dp", b.right <= 361.dp)
            assertTrue("$tag clipped left=${b.left} < -0.5dp", b.left >= (-0.5).dp)
            b.top.value
        }
        val maxTopDiff = (tops.maxOrNull() ?: 0f) - (tops.minOrNull() ?: 0f)
        assertTrue("Header controls wrapped across rows: topDiff=$maxTopDiff", abs(maxTopDiff) <= 4f)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityFocusHierarchyE38Test {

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
    fun mainActivity_topBarContextualAndSilentDockAllFiveTabs48dp() {
        activityRule.waitForIdle()

        // 5 abas no Drawer todas >= 48dp (Bottom Dock oculto em NAV_STYLE=DRAWER)
        activityRule.onNodeWithTag("lexi_bottom_dock_container").assertDoesNotExist()
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()

        val allTabs = listOf(
            "tab_button_lexico",
            "tab_button_conversa",
            "tab_button_escrita",
            "tab_button_ajustes",
            "tab_button_plugins"
        )
        allTabs.forEach { tabTag ->
            val b = activityRule.onNodeWithTag(tabTag).getUnclippedBoundsInRoot()
            assertTrue("$tabTag height=${b.height} < 48dp", b.height >= 47.9.dp)
        }

        // Léxico exibe TopBar FULL com cobertura Pareto e botão + Conteúdo
        activityRule.onNodeWithTag("tab_button_lexico").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("top_bar_pareto_coverage_section").assertIsDisplayed()
        activityRule.onNodeWithTag("import_doc_button").assertDoesNotExist()
        val fullTopBarHeight = activityRule.onNodeWithTag("global_top_bar").getUnclippedBoundsInRoot().height

        // Demais abas usam TopBar COMPACT sem barra Pareto e estritamente mais baixa
        listOf(
            "tab_button_conversa",
            "tab_button_escrita",
            "tab_button_ajustes",
            "tab_button_plugins"
        ).forEach { tabTag ->
            activityRule.onNodeWithTag("chat_sessions_button").performClick()
            activityRule.waitForIdle()
            activityRule.onNodeWithTag(tabTag).performClick()
            activityRule.waitForIdle()
            activityRule.onNodeWithTag("top_bar_pareto_coverage_section").assertDoesNotExist()
            val compactHeight = activityRule.onNodeWithTag("global_top_bar").getUnclippedBoundsInRoot().height
            assertTrue(
                "$tabTag compactTopBarHeight=$compactHeight not significantly smaller than full=$fullTopBarHeight",
                compactHeight < fullTopBarHeight * 0.75f
            )
        }
    }
}
