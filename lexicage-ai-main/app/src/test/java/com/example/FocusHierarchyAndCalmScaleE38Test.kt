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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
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
            "chat_word_count_pill"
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

        // O antigo "⚙ Ações do chat" (chat_audio_controls_toggle) saiu do cabeçalho (estilo Gemini):
        // a tag agora envolve o "+" do composer, que abre o sheet "Ferramentas da sessão".
        val audioToggle = composeRule.onNodeWithTag("chat_audio_controls_toggle")
        audioToggle.assertIsDisplayed()
        val audioBounds = audioToggle.getUnclippedBoundsInRoot()
        assertTrue("chat_audio_controls_toggle height=${audioBounds.height} < 48dp", audioBounds.height >= 47.9.dp)
        assertTrue("chat_audio_controls_toggle width=${audioBounds.width} < 48dp", audioBounds.width >= 47.9.dp)
        assertTrue("chat_audio_controls_toggle clipped right=${audioBounds.right} > 361dp", audioBounds.right <= 361.dp)
        assertTrue("chat_audio_controls_toggle clipped left=${audioBounds.left} < -0.5dp", audioBounds.left >= (-0.5).dp)
        assertTrue(
            "chat_audio_controls_toggle should sit below the header (composer), top=${audioBounds.top} header bottom=${headerBounds.bottom}",
            audioBounds.top >= headerBounds.bottom - 0.5.dp
        )
        assertTrue(
            composeRule.onAllNodesWithTag("chat_tetris_toggle_btn").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("chat_global_translation_toggle").fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        listOf(
            "chat_tetris_toggle_btn",
            "chat_global_translation_toggle",
            "audio_hint_button",
            "auditory_focus_toggle"
        ).forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue("$tag height=${b.height} < 48dp", b.height >= 47.9.dp)
            assertTrue("$tag clipped right=${b.right} > 361dp", b.right <= 361.dp)
            assertTrue("$tag clipped left=${b.left} < -0.5dp", b.left >= (-0.5).dp)
            assertTrue("$tag should not live in the header", b.top >= headerBounds.bottom - 0.5.dp)
        }
        // Tag padrão (contêiner externo) e tag legada (linha clicável) existem uma única vez cada.
        composeRule.onAllNodesWithTag("session_tool_tetris").assertCountEquals(1)
        composeRule.onAllNodesWithTag("chat_tetris_toggle_btn").assertCountEquals(1)
        composeRule.onAllNodesWithTag("session_tool_auditory_focus").assertCountEquals(1)
        composeRule.onAllNodesWithTag("auditory_focus_toggle").assertCountEquals(1)
        // Linhas liga/desliga são anunciadas como Switch com estado (TalkBack / assertIsOn/Off).
        composeRule.onNodeWithTag("auditory_focus_toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))
        // Ações únicas (não toggle) continuam como botão, sem estado liga/desliga.
        composeRule.onNodeWithTag("audio_hint_button")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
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

        // P13: 3 destinos no Drawer (Biblioteca, Conversa, Você) todos >= 48dp (Bottom Dock oculto
        // em NAV_STYLE=DRAWER). Escrita é sub-aba da Biblioteca; a loja de plugins fica no "Todos"
        // da faixa de plugins do drawer (recolhida por padrão) e na sub-aba Ferramentas de Você.
        activityRule.onNodeWithTag("lexi_bottom_dock_container").assertDoesNotExist()
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()

        val drawerDestinations = listOf(
            "tab_button_lexico",
            "tab_button_conversa",
            "tab_button_ajustes"
        )
        drawerDestinations.forEach { tabTag ->
            val b = activityRule.onNodeWithTag(tabTag).getUnclippedBoundsInRoot()
            assertTrue("$tabTag height=${b.height} < 48dp", b.height >= 47.9.dp)
        }
        // Expande a faixa de plugins para expor tab_button_plugins (permanece expandida).
        activityRule.onNodeWithTag("drawer_plugins_expand_toggle").performClick()
        activityRule.waitForIdle()
        val pluginsBounds = activityRule.onNodeWithTag("tab_button_plugins").getUnclippedBoundsInRoot()
        assertTrue("tab_button_plugins height=${pluginsBounds.height} < 48dp", pluginsBounds.height >= 47.9.dp)

        // Léxico exibe TopBar FULL com cobertura Pareto e botão + Conteúdo
        activityRule.onNodeWithTag("tab_button_lexico").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("top_bar_pareto_coverage_section").assertIsDisplayed()
        activityRule.onNodeWithTag("import_doc_button").assertDoesNotExist()
        val fullTopBarHeight = activityRule.onNodeWithTag("global_top_bar").getUnclippedBoundsInRoot().height

        // Sub-aba Escrita (seletor da Biblioteca) também com alvo >= 48dp
        val escritaBounds = activityRule.onNodeWithTag("tab_button_escrita").getUnclippedBoundsInRoot()
        assertTrue("tab_button_escrita height=${escritaBounds.height} < 48dp", escritaBounds.height >= 47.9.dp)

        // Demais destinos/sub-abas usam TopBar COMPACT sem barra Pareto e estritamente mais baixa.
        // Cada entrada é o caminho de tags tocado depois de abrir o Drawer.
        listOf(
            listOf("tab_button_conversa"),
            listOf("tab_button_lexico", "tab_button_escrita"),
            listOf("tab_button_ajustes", "voce_subtab_ajustes"),
            listOf("tab_button_plugins")
        ).forEach { path ->
            val tabTag = path.last()
            activityRule.onNodeWithTag("chat_sessions_button").performClick()
            activityRule.waitForIdle()
            path.forEach { step ->
                activityRule.onNodeWithTag(step).performClick()
                activityRule.waitForIdle()
            }
            activityRule.onNodeWithTag("top_bar_pareto_coverage_section").assertDoesNotExist()
            val compactHeight = activityRule.onNodeWithTag("global_top_bar").getUnclippedBoundsInRoot().height
            assertTrue(
                "$tabTag compactTopBarHeight=$compactHeight not significantly smaller than full=$fullTopBarHeight",
                compactHeight < fullTopBarHeight * 0.75f
            )
        }
    }
}
