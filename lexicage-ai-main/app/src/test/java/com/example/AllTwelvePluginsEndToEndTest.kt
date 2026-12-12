package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.ui.screens.ActivePluginWorkspaceModal
import com.example.ui.screens.PluginStoreScreen
import com.example.ui.screens.bindPluginRegistryUIContracts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AllTwelvePluginsEndToEndTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var registry: PluginRegistry
    private lateinit var bridge: LexiCoreBridge
    private lateinit var themeConfig: ThemeConfig

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        registry = PluginRegistry.getInstance(context)
        bindPluginRegistryUIContracts(registry)
        bridge = LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT
        )
        registry.initializeInstalledPlugins(bridge)
        themeConfig = ThemeConfig.Default
    }

    @Test
    fun allTwelvePluginsHaveValidContractsAndStorieIsFirst() {
        val catalog = PluginRegistry.DEFAULT_CATALOG
        assertEquals(13, catalog.size) // ADR-0021: 12 originais + connector_google_docs
        assertEquals(PluginRegistry.PLUGIN_STORIE_STUDIO, catalog.first().id)

        catalog.forEach { descriptor ->
            assertTrue(
                "Contrato inválido para ${descriptor.id}",
                registry.isContractValid(descriptor.id)
            )
            assertNotNull(registry.getContract(descriptor.id))
        }
    }

    @Test
    fun pluginStoreScreenSupportsTabsSearchFiltersPinAndInstall() {
        composeRule.setContent {
            val plugins by registry.plugins.collectAsState()
            PluginStoreScreen(
                plugins = plugins,
                currentTheme = themeConfig,
                currentLanguage = AppLanguage.PT,
                onDownloadPlugin = { id -> registry.installPluginImmediate(id, bridge) },
                onUninstallPlugin = { id -> registry.uninstallPlugin(id, bridge) },
                onOpenPlugin = { id -> registry.openPluginWorkspace(id) },
                onTogglePinPlugin = { id -> registry.togglePinToTopBar(id) }
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plugin_store_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("plugin_filter_ALL").assertIsDisplayed()
        composeRule.onNodeWithTag("plugin_filter_INSTALLED").assertIsDisplayed()

        // Search Obsidian and verify card renders
        composeRule.onNodeWithTag("plugin_search_input").performTextReplacement("Obsidian")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plugin_card_${PluginRegistry.PLUGIN_OBSIDIAN_VAULT}")
            .performScrollTo()
            .assertIsDisplayed()

        // Clear search, toggle filters, switch to Installed tab
        composeRule.onNodeWithTag("plugin_search_input").performTextReplacement("")
        composeRule.onNodeWithTag("plugin_filter_STUDY").performClick()
        composeRule.onNodeWithTag("plugin_filter_ALL").performClick()
        composeRule.onNodeWithTag("plugin_filter_INSTALLED").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plugin_installed_list").assertIsDisplayed()
    }

    @Test
    fun openAndExerciseAllTwelvePluginWorkspacesWithoutCrash() {
        val spokenTexts = mutableListOf<String>()
        val extractedTitles = mutableListOf<String>()
        val testBridge = LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT",
            onSpeakText = { spokenTexts.add(it) },
            onExtractLemmas = { title, _ -> extractedTitles.add(title) }
        )

        val currentPluginState = mutableStateOf<String?>(null)
        var closedCount = 0

        composeRule.setContent {
            val pid = currentPluginState.value
            if (pid != null) {
                ActivePluginWorkspaceModal(
                    pluginId = pid,
                    bridge = testBridge,
                    currentTheme = themeConfig,
                    onClose = {
                        closedCount++
                        currentPluginState.value = null
                    },
                    pluginRegistry = registry
                )
            }
        }

        val traceFile = java.io.File(System.getProperty("java.io.tmpdir"), "e2e_plugin_trace.log")
        traceFile.writeText("START\n")
        PluginRegistry.DEFAULT_CATALOG.forEach { descriptor ->
            traceFile.appendText("OPEN ${descriptor.id}\n")
            registry.installPluginImmediate(descriptor.id, testBridge)
            composeRule.runOnUiThread {
                currentPluginState.value = descriptor.id
            }
            composeRule.waitForIdle()
            traceFile.appendText("IDLE_OPEN ${descriptor.id}\n")

            composeRule.onNodeWithTag("active_plugin_workspace_${descriptor.id}")
                .assertIsDisplayed()

            when (descriptor.id) {
                PluginRegistry.PLUGIN_STORIE_STUDIO -> {
                    traceFile.appendText("S1 import_btn\n")
                    composeRule.onNodeWithTag("storie_import_button").assertExists()
                    traceFile.appendText("S2 assert_card1\n")
                    composeRule.onNodeWithTag("storie_reading_stream").performScrollToNode(hasTestTag("storie_paragraph_card_1"))
                    composeRule.onNodeWithTag("storie_paragraph_card_1").assertExists()
                    traceFile.appendText("S4 tts1\n")
                    composeRule.onNodeWithTag("storie_tts_button_1").assertExists().performClick()
                    assertTrue(spokenTexts.isNotEmpty() && spokenTexts.last().isNotBlank())
                    traceFile.appendText("S5 tts2\n")
                    composeRule.onNodeWithTag("storie_tts_button_1").assertExists().performClick()
                    assertEquals("", spokenTexts.last())
                    traceFile.appendText("S6 mirror_toggle\n")
                    composeRule.onNodeWithTag("storie_mirror_toggle_1").assertExists().performClick()
                    traceFile.appendText("S7 mirror_box\n")
                    composeRule.onNodeWithTag("storie_mirror_box_1").assertExists()
                    traceFile.appendText("S8 open_import\n")
                    composeRule.onNodeWithTag("storie_import_button").assertExists().performClick()
                    traceFile.appendText("S9 assert_import\n")
                    composeRule.onNodeWithTag("storie_import_dialog").assertExists()
                    traceFile.appendText("S10 cefr\n")
                    composeRule.onNodeWithTag("storie_cefr_B2").assertExists().performClick()
                    traceFile.appendText("S11 close_dialog\n")
                    composeRule.onNodeWithTag("storie_dialog_close_button").assertExists().performClick()
                    traceFile.appendText("S12 done_storie\n")
                }

                PluginRegistry.PLUGIN_FLASHCARDS -> {
                    composeRule.waitForIdle()
                }

                PluginRegistry.PLUGIN_VOCABOLARIO -> {
                    composeRule.waitForIdle()
                }

                PluginRegistry.PLUGIN_IMITAZIONE -> {
                    composeRule.onNodeWithTag("imitazione_shadowing_workspace").assertIsDisplayed()
                    composeRule.onNodeWithTag("imitazione_target_card").assertIsDisplayed()
                    composeRule.onNodeWithTag("btn_imitazione_play_native").performClick()
                    assertTrue(spokenTexts.last().isNotBlank())
                }

                PluginRegistry.PLUGIN_DIALOGHI -> {
                    composeRule.waitForIdle()
                }

                PluginRegistry.PLUGIN_ANKI_NOTION -> {
                    composeRule.onNodeWithTag("connector_tab_notion").performClick()
                    composeRule.onNodeWithTag("connector_tab_anki").performClick()
                    composeRule.onNodeWithTag("button_copy_connector_payload").performClick()
                }

                PluginRegistry.PLUGIN_ITALIAN_READER -> {
                    composeRule.onNodeWithTag("button_extract_article_1click")
                        .performScrollTo()
                        .performClick()
                    assertTrue(extractedTitles.isNotEmpty())
                }

                PluginRegistry.PLUGIN_OBSIDIAN_VAULT -> {
                    composeRule.onNodeWithTag("button_saf_export_obsidian").assertIsDisplayed()
                    composeRule.onNodeWithTag("button_sync_obsidian_vault").performClick()
                }

                PluginRegistry.PLUGIN_LYRIC_SYNC -> {
                    composeRule.onNodeWithTag("button_toggle_auditory_cloze").performClick()
                    composeRule.onNodeWithTag("button_lyric_play_pause").performClick()
                    composeRule.onNodeWithTag("button_lyric_play_pause").performClick()
                }

                PluginRegistry.PLUGIN_SOCRATIC_CAGE -> {
                    composeRule.onNodeWithTag("socratic_cage_input")
                        .performScrollTo()
                        .performTextInput("Buon giorno professore!")
                    composeRule.onNodeWithTag("button_socratic_send")
                        .performScrollTo()
                        .performClick()
                }

                PluginRegistry.PLUGIN_GRADED_STORY -> {
                    composeRule.onNodeWithTag("button_generate_graded_story").performClick()
                }

                PluginRegistry.PLUGIN_SHADOWING_LAB -> {
                    composeRule.onNodeWithTag("button_shadowing_record").assertIsDisplayed()
                }
            }

            composeRule.onNodeWithTag("button_close_plugin_workspace").performClick()
            composeRule.waitForIdle()
            assertFalse(currentPluginState.value != null)
        }

        assertEquals(13, closedCount) // ADR-0021: 13 plugins no catálogo
    }
}
