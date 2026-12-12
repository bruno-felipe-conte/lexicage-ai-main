package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.PluginRegistry
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.components.ImportTextDialog
import com.example.ui.screens.ActivePluginWorkspaceModal
import com.example.ui.screens.PluginStoreFilter
import com.example.ui.screens.PluginStoreScreen
import com.example.ui.screens.bindPluginRegistryUIContracts
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Suíte E2E Opaque-Box para Harmonização Liquid Glass (R1–R4):
 * - Tier 1: Cobertura funcional completa de AjustesScreen, PluginStoreScreen, ImportTextDialog e ActivePluginWorkspaceModal.
 * - Tier 4: Jornada ponta a ponta completa na MainActivity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class LiquidGlassHarmonizationE2ETest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var registry: PluginRegistry
    private lateinit var bridge: LexiCoreBridge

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
    }

    // =========================================================================
    // TIER 1: FEATURE COVERAGE
    // =========================================================================

    @Test
    fun tier1_ajustesScreen_allFiveTabsSubSegmentsAndCardsWork() {
        var appliedThemeName = ""
        var resetTriggered = false

        composeRule.setContent {
            var activeTheme by remember { mutableStateOf(ThemeConfig.Default) }
            var llmConfig by remember { mutableStateOf(LLMConfig(provider = LLMProvider.GEMINI)) }
            var useLocalServer by remember { mutableStateOf(false) }

            MyApplicationTheme(themeConfig = activeTheme) {
                AjustesScreen(
                    currentTheme = activeTheme,
                    useLocalServer = useLocalServer,
                    llmConfig = llmConfig,
                    availableGeminiModels = listOf("gemini-2.5-flash", "gemini-2.5-pro"),
                    isFetchingModels = false,
                    consolidatedCount = 14,
                    masteredCount = 7,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = {
                        activeTheme = it
                        appliedThemeName = it.themeName
                    },
                    onToggleUseLocalServer = { useLocalServer = it },
                    onUpdateLlmProvider = { provider -> llmConfig = llmConfig.copy(provider = provider) },
                    onUpdateGeminiKey = { key -> llmConfig = llmConfig.copy(geminiApiKey = key) },
                    onSelectGeminiModel = { model -> llmConfig = llmConfig.copy(geminiSelectedModel = model) },
                    onRefreshGeminiModels = {},
                    onUpdateCustomLlm = { url, key, model, fallbacks ->
                        llmConfig = llmConfig.copy(
                            customBaseUrl = url,
                            customApiKey = key,
                            customPrimaryModel = model,
                            customFallbackModels = fallbacks
                        )
                    },
                    onUpdateOllama = { url, model ->
                        llmConfig = llmConfig.copy(ollamaBaseUrl = url, ollamaModel = model)
                    },
                    onExportJson = { """{"exported":true}""" },
                    onExportAnki = { "acqua;água" },
                    onResetDatabase = { resetTriggered = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Hub em categorias (ADR 0038 / RF-120): IA Essencial, Idioma, 6 Temas + entrada Avançado
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_connection_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("gemini_settings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_languages").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_languages_manager_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_appearance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_selector_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Midnight Obsidian").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Midnight Obsidian", appliedThemeName)
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        // Entra em Inteligência Artificial em tela única (E60)
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_connection_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_custom_server_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_native_catalog_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("native_llm_catalog_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("native_catalog_tab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("native_installed_tab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("native_catalog_tab").performClick()
        composeRule.waitForIdle()

        // Categoria Dados (Exportar + Backup/Restaurar + Clarity + Reset)
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_data").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("data_export_unified_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("data_privacy_retention_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_clarity_opt_in").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("data_wipe_all_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Resetar Dados?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_reset_srs_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(resetTriggered)
    }

    @Test
    fun tier1_pluginStoreScreen_tabsAllSixFiltersSearchInstallPinOpenUninstallAndEmptyState() {
        var openedPluginId: String? = null
        if (registry.plugins.value.any { it.id == PluginRegistry.PLUGIN_FLASHCARDS && it.isInstalled }) {
            registry.uninstallPlugin(PluginRegistry.PLUGIN_FLASHCARDS, bridge)
        }

        composeRule.setContent {
            val plugins by registry.plugins.collectAsState()
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                PluginStoreScreen(
                    plugins = plugins,
                    currentTheme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDownloadPlugin = { id -> registry.installPluginImmediate(id, bridge) },
                    onUninstallPlugin = { id -> registry.uninstallPlugin(id, bridge) },
                    onOpenPlugin = { id ->
                        openedPluginId = id
                        registry.openPluginWorkspace(id)
                    },
                    onTogglePinPlugin = { id -> registry.togglePinToTopBar(id) }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plugin_store_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("plugin_filter_ALL").assertIsDisplayed()
        composeRule.onNodeWithTag("plugin_filter_INSTALLED").assertIsDisplayed()

        // Valida todos os 6 filtros
        PluginStoreFilter.entries.forEach { filter ->
            composeRule.onNodeWithTag("plugin_filter_${filter.name}")
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()
        }

        // Seleciona Disponíveis -> instala Flashcards FSRS -> fixa -> abre -> desinstala
        composeRule.onNodeWithTag("plugin_filter_AVAILABLE").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plugin_catalog_list")
            .performScrollToNode(hasTestTag("plugin_card_${PluginRegistry.PLUGIN_FLASHCARDS}"))
        composeRule.onNodeWithTag("button_install_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Alterna para aba Instalados e verifica botões do plugin instalado
        composeRule.onNodeWithTag("plugin_filter_ALL").performScrollTo().performClick()
        composeRule.onNodeWithTag("plugin_filter_INSTALLED").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plugin_installed_list")
            .performScrollToNode(hasTestTag("plugin_card_${PluginRegistry.PLUGIN_FLASHCARDS}"))

        composeRule.onNodeWithTag("button_pin_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("button_open_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
            .performScrollTo()
            .performClick()
        assertEquals(PluginRegistry.PLUGIN_FLASHCARDS, openedPluginId)

        composeRule.onNodeWithTag("button_uninstall_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Estado vazio via busca inexistente
        composeRule.onNodeWithTag("plugin_filter_ALL").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plugin_catalog_list")
            .performScrollToNode(hasTestTag("plugin_search_input"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plugin_search_input").performTextReplacement("zzznonexistentpluginxyz")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Nenhum plugin encontrado").assertIsDisplayed()
    }

    @Test
    fun tier1_importTextDialog_titleBodyPasteEnableStateAndDismiss() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("italian", "Nel mezzo del cammin di nostra vita"))

        var extractedTitle: String? = null
        var extractedBody: String? = null
        var dismissedCount = 0

        composeRule.setContent {
            var showDialog by remember { mutableStateOf(true) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                if (showDialog) {
                    ImportTextDialog(
                        theme = ThemeConfig.Default,
                        onDismiss = {
                            dismissedCount++
                            showDialog = false
                        },
                        onExtractText = { title, text ->
                            extractedTitle = title
                            extractedBody = text
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Inicialmente o CTA deve estar desabilitado (texto vazio)
        composeRule.onNodeWithText("Colar Texto para Aprender").assertIsDisplayed()
        composeRule.onNodeWithText("Processar Texto").assertIsNotEnabled()

        // Preenche título e usa botão "Colar"
        val textFields = composeRule.onAllNodes(hasSetTextAction())
        textFields[0].performTextInput("Divina Commedia")
        composeRule.onNodeWithText("Colar").performClick()
        composeRule.waitForIdle()

        // Agora o CTA fica habilitado e dispara onExtractText + onDismiss
        composeRule.onNodeWithText("Processar Texto")
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("Divina Commedia", extractedTitle)
        assertEquals("Nel mezzo del cammin di nostra vita", extractedBody)
        assertEquals(1, dismissedCount)
    }

    @Test
    fun tier1_importTextDialog_closeButtonDismissesWithoutExtracting() {
        var extractedCalled = false
        var dismissed = false

        composeRule.setContent {
            var showDialog by remember { mutableStateOf(true) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                if (showDialog) {
                    ImportTextDialog(
                        theme = ThemeConfig.Default,
                        onDismiss = {
                            dismissed = true
                            showDialog = false
                        },
                        onExtractText = { _, _ -> extractedCalled = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Fechar").performClick()
        composeRule.waitForIdle()

        assertTrue(dismissed)
        assertFalse(extractedCalled)
        assertTrue(composeRule.onAllNodesWithText("Colar Texto para Aprender").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun tier1_activePluginWorkspaceModal_openBridgeBannerAndClose() {
        val pluginId = PluginRegistry.PLUGIN_STORIE_STUDIO
        registry.installPluginImmediate(pluginId, bridge)

        composeRule.setContent {
            val plugins by registry.plugins.collectAsState()
            var activeId by remember { mutableStateOf<String?>(null) }

            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                PluginStoreScreen(
                    plugins = plugins,
                    currentTheme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDownloadPlugin = { id -> registry.installPluginImmediate(id, bridge) },
                    onUninstallPlugin = { id -> registry.uninstallPlugin(id, bridge) },
                    onOpenPlugin = { id -> activeId = id },
                    onTogglePinPlugin = { id -> registry.togglePinToTopBar(id) }
                )
                activeId?.let { pid ->
                    ActivePluginWorkspaceModal(
                        pluginId = pid,
                        bridge = bridge,
                        currentTheme = ThemeConfig.Default,
                        onClose = { activeId = null },
                        pluginRegistry = registry
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Abre via botão na PluginStoreScreen
        composeRule.onNodeWithTag("plugin_catalog_list")
            .performScrollToNode(hasTestTag("plugin_card_$pluginId"))
        composeRule.onNodeWithTag("button_open_plugin_$pluginId")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_plugin_workspace_$pluginId").assertIsDisplayed()

        // Publica evento na ponte e verifica banner reativo no modal
        bridge.publishEvent(
            LexiPluginEvent.OnLemmaExtracted(
                sourceTitle = "Inferno I",
                count = 4,
                words = listOf("selva", "oscura", "vita", "cammin")
            )
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lexi_core_bridge_event_banner").assertIsDisplayed()
        composeRule.onNodeWithText("4 lemas extraídos", substring = true).assertIsDisplayed()

        // Fecha pelo botão fechar do modal
        composeRule.onNodeWithTag("button_close_plugin_workspace").performClick()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithTag("active_plugin_workspace_$pluginId")
                .fetchSemanticsNodes()
                .isEmpty()
        )
    }
}

/**
 * Tier 4: Jornada completa de usuário na MainActivity real.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityRealWorldJourneyE2ETest {

    @get:Rule
    val activityRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun tier4_fullMainActivityJourney_themesOfflineModelsPluginsAndImportDialog() {
        activityRule.waitForIdle()

        // 1. Navega para Ajustes (Visão Básica) via Drawer e seleciona Midnight Obsidian e Floresta Nórdica
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_ajustes").performClick()
        activityRule.waitForIdle()

        activityRule.onNodeWithTag("settings_category_appearance").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("theme_selector_card").performScrollTo().assertIsDisplayed()
        activityRule.onNodeWithText("Midnight Obsidian").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithText("Floresta Nórdica").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("settings_category_back_btn").performClick()
        activityRule.waitForIdle()

        // 2. Vai para Inteligência Artificial -> Modelos Offline inline e retorna
        activityRule.onNodeWithTag("settings_category_ai")
            .performScrollTo()
            .performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("open_native_catalog_btn")
            .performScrollTo()
            .performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("native_llm_catalog_card")
            .performScrollTo()
            .assertIsDisplayed()
        activityRule.onNodeWithText("Gemma 3 1B-IT")
            .performScrollTo()
            .assertIsDisplayed()

        activityRule.onNodeWithTag("settings_category_back_btn").performClick()
        activityRule.waitForIdle()

        // 3. Vai para Plugins via Drawer -> abre gaveta de plugins -> filtra por STUDY e busca -> instala/abre workspace -> fecha modal
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("drawer_plugins_expand_toggle").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_plugins").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("plugin_store_screen").assertIsDisplayed()

        activityRule.onNodeWithTag("plugin_filter_STUDY").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("plugin_search_input").performTextReplacement("Flashcards")
        activityRule.waitForIdle()

        val installButtons = activityRule
            .onAllNodesWithTag("button_install_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
            .fetchSemanticsNodes()
        if (installButtons.isNotEmpty()) {
            activityRule.onNodeWithTag("button_install_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
                .performScrollTo()
                .performClick()
            activityRule.waitUntil(timeoutMillis = 5_000L) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper(200, java.util.concurrent.TimeUnit.MILLISECONDS)
                activityRule
                    .onAllNodesWithTag("button_open_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        }

        activityRule.onNodeWithTag("button_open_plugin_${PluginRegistry.PLUGIN_FLASHCARDS}")
            .performScrollTo()
            .performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("active_plugin_workspace_${PluginRegistry.PLUGIN_FLASHCARDS}")
            .assertIsDisplayed()
        activityRule.onNodeWithTag("button_close_plugin_workspace").performClick()
        activityRule.waitForIdle()

        // 4. Retorna ao Léxico via Drawer e abre/fecha ImportTextDialog via modal unificado + Conteúdo
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_lexico").performClick()
        activityRule.waitForIdle()

        activityRule.onNodeWithTag("tab_button_conversa").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("chat_attach_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("add_content_paste_text_btn").performClick()
        activityRule.waitForIdle()

        activityRule.onNodeWithText("Processar Texto").assertIsDisplayed()
        activityRule.onNodeWithContentDescription("Fechar").performClick()
        activityRule.waitForIdle()
    }
}
