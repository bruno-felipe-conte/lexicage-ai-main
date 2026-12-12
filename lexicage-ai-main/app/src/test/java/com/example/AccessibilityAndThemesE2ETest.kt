package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.pow

private fun ComposeContentTestRule.assertTouchTargetMin48dp(
    node: SemanticsNodeInteraction,
    label: String,
    checkWidthAlso: Boolean = false
) {
    val bounds = node.getUnclippedBoundsInRoot()
    val height = bounds.height
    val width = bounds.width
    assertTrue(
        "WCAG 2.2 AA violation on '$label': height was $height (expected >= 48.dp)",
        height >= 47.9.dp
    )
    if (checkWidthAlso) {
        assertTrue(
            "WCAG 2.2 AA violation on '$label': width was $width (expected >= 48.dp)",
            width >= 47.9.dp
        )
    }
}

private fun ComposeContentTestRule.assertFitsHorizontallyInViewport(
    node: SemanticsNodeInteraction,
    label: String
) {
    val rootBounds = onAllNodes(isRoot()).onFirst().getUnclippedBoundsInRoot()
    val bounds = node.getUnclippedBoundsInRoot()
    assertTrue(
        "Viewport clipping on '$label': left=${bounds.left} < 0.dp",
        bounds.left >= (-0.5).dp
    )
    assertTrue(
        "Viewport overflow on '$label': right=${bounds.right} > rootRight=${rootBounds.right}",
        bounds.right <= rootBounds.right + 1.dp
    )
}

private fun relativeLuminance(color: Color): Double {
    fun lin(c: Float): Double {
        val d = c.toDouble()
        return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * lin(color.red) + 0.7152 * lin(color.green) + 0.0722 * lin(color.blue)
}

private fun allSixOfficialThemes(): List<ThemeConfig> = listOf(
    ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON),
    ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON),
    ThemeConfig.fromJson(ThemeConfig.NORDIC_SAGE_LIGHT_JSON),
    ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON),
    ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON),
    ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON)
)

/**
 * Tier 2 (WCAG 2.2 AA >= 48dp em 412dp) + Tier 3 (6 Temas Dinâmicos & @Immutable).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AccessibilityAndThemesE2ETest {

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
    // TIER 2: WCAG 2.2 AA 48dp TOUCH TARGETS (412dp)
    // =========================================================================

    @Test
    fun tier2_pluginStoreAndWorkspaceModal_allInteractiveTargetsAtLeast48dp() {
        val installedId = PluginRegistry.PLUGIN_STORIE_STUDIO
        val availableId = PluginRegistry.PLUGIN_FLASHCARDS
        registry.installPluginImmediate(installedId, bridge)
        registry.uninstallPlugin(availableId, bridge)

        composeRule.setContent {
            val plugins by registry.plugins.collectAsState()
            var activePluginId by remember { mutableStateOf<String?>(null) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                PluginStoreScreen(
                    plugins = plugins,
                    currentTheme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDownloadPlugin = { id -> registry.installPluginImmediate(id, bridge) },
                    onUninstallPlugin = { id -> registry.uninstallPlugin(id, bridge) },
                    onOpenPlugin = { id -> activePluginId = id },
                    onTogglePinPlugin = { id -> registry.togglePinToTopBar(id) }
                )
                activePluginId?.let { pid ->
                    ActivePluginWorkspaceModal(
                        pluginId = pid,
                        bridge = bridge,
                        currentTheme = ThemeConfig.Default,
                        onClose = { activePluginId = null },
                        pluginRegistry = registry
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Tabs principais
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("plugin_filter_ALL"),
            "plugin_filter_ALL"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("plugin_filter_INSTALLED"),
            "plugin_filter_INSTALLED"
        )

        // Todas as 6 pílulas de filtro (anteriormente 40dp -> alvo R2 = 48dp)
        PluginStoreFilter.entries.forEach { filter ->
            val node = composeRule.onNodeWithTag("plugin_filter_${filter.name}").performScrollTo()
            composeRule.assertTouchTargetMin48dp(node, "plugin_filter_${filter.name}")
        }

        // Plugin disponível: botão Instalar >= 48dp
        composeRule.onNodeWithTag("plugin_catalog_list")
            .performScrollToNode(hasTestTag("plugin_card_$availableId"))
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("button_install_plugin_$availableId").performScrollTo(),
            "button_install_plugin_$availableId"
        )

        // Plugin instalado: Abrir, Fixar e Desinstalar >= 48dp
        composeRule.onNodeWithTag("plugin_catalog_list")
            .performScrollToNode(hasTestTag("plugin_card_$installedId"))
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("button_open_plugin_$installedId").performScrollTo(),
            "button_open_plugin_$installedId"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("button_pin_plugin_$installedId").performScrollTo(),
            "button_pin_plugin_$installedId",
            checkWidthAlso = true
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("button_uninstall_plugin_$installedId").performScrollTo(),
            "button_uninstall_plugin_$installedId",
            checkWidthAlso = true
        )

        // Abre workspace e valida botão fechar >= 48dp
        composeRule.onNodeWithTag("button_open_plugin_$installedId").performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("button_close_plugin_workspace"),
            "button_close_plugin_workspace",
            checkWidthAlso = true
        )
    }

    @Test
    fun tier2_importTextDialog_closePasteAndCtaTargetsAtLeast48dp() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ImportTextDialog(
                    theme = ThemeConfig.Default,
                    onDismiss = {},
                    onExtractText = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithContentDescription("Fechar"),
            "ImportTextDialog.Fechar",
            checkWidthAlso = true
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithText("Colar"),
            "ImportTextDialog.Colar"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithText("Processar Texto"),
            "ImportTextDialog.Processar"
        )
    }

    @Test
    fun tier2_ajustesScreen_tabsSegmentsButtonsAndPresetChipsAtLeast48dp() {
        composeRule.setContent {
            var llmConfig by remember { mutableStateOf(LLMConfig(provider = LLMProvider.GEMINI)) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = llmConfig,
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 5,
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

        // Sub-tela IA >= 48dp (ADR 0038)
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("ai_mode_cloud_btn").performScrollTo(),
            "ai_mode_cloud_btn"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("ai_mode_offline_btn").performScrollTo(),
            "ai_mode_offline_btn"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("save_gemini_key_btn").performScrollTo(),
            "save_gemini_key_btn"
        )
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        // Sub-tela Idiomas >= 48dp
        composeRule.onNodeWithTag("settings_category_languages").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("study_add_language_drawer_toggle").performScrollTo(),
            "study_add_language_drawer_toggle"
        )
        composeRule.onNodeWithTag("study_add_language_drawer_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("add_builtin_lang_en").performScrollTo(),
            "add_builtin_lang_en"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("add_builtin_lang_it").performScrollTo(),
            "add_builtin_lang_it"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("add_custom_language_btn").performScrollTo(),
            "add_custom_language_btn"
        )
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        // IA em tela única (sem "Avançado" / E60): todos os botões de ação >= 48dp
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("ai_test_connection_btn").performScrollTo(),
            "ai_test_connection_btn"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("ai_custom_server_toggle").performScrollTo(),
            "ai_custom_server_toggle"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("open_native_catalog_btn").performScrollTo(),
            "open_native_catalog_btn"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("ai_more_options_toggle").performScrollTo(),
            "ai_more_options_toggle"
        )
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        // Sub-tela Dados consolidados >= 48dp
        composeRule.onNodeWithTag("settings_category_data").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("data_export_action_btn").performScrollTo(),
            "data_export_action_btn"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("btn_backup_export_json").performScrollTo(),
            "btn_backup_export_json"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("data_privacy_retention_row").performScrollTo(),
            "data_privacy_retention_row"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("data_wipe_all_btn").performScrollTo(),
            "data_wipe_all_btn"
        )
    }

    // =========================================================================
    // TIER 3: 6 DYNAMIC THEMES POLARITY + RENDERING + @Immutable STABILITY
    // =========================================================================

    @Test
    fun tier3_allSixThemes_materialColorSchemeMatchesDarkLightPolarityWithoutSystemDarkMode() {
        val themes = allSixOfficialThemes()
        assertEquals(6, themes.size)

        var themeState by mutableStateOf(themes.first())
        var capturedOnPrimary: Color? = null
        var capturedBackground: Color? = null

        composeRule.setContent {
            // Simula sistema claro (darkTheme = false) para capturar bug de polaridade em Midnight/Floresta
            MyApplicationTheme(themeConfig = themeState, darkTheme = false) {
                capturedOnPrimary = MaterialTheme.colorScheme.onPrimary
                capturedBackground = MaterialTheme.colorScheme.background
            }
        }

        themes.forEach { theme ->
            composeRule.runOnUiThread { themeState = theme }
            composeRule.waitForIdle()

            val bgLum = relativeLuminance(capturedBackground!!)
            if (theme.isDark) {
                assertTrue(
                    "Theme ${theme.themeName} expected dark background luminance < 0.5, was $bgLum",
                    bgLum < 0.5
                )
                assertEquals(
                    "Theme ${theme.themeName} is dark so MaterialTheme.colorScheme.onPrimary must be Color.Black (darkColorScheme)",
                    Color.Black,
                    capturedOnPrimary
                )
            } else {
                assertTrue(
                    "Theme ${theme.themeName} expected light background luminance >= 0.5, was $bgLum",
                    bgLum >= 0.5
                )
                assertEquals(
                    "Theme ${theme.themeName} is light so MaterialTheme.colorScheme.onPrimary must be Color.White (lightColorScheme)",
                    Color.White,
                    capturedOnPrimary
                )
            }
        }
    }

    @Test
    fun tier3_allSixThemes_renderAjustesPluginStoreImportDialogAndWorkspaceWithoutCrash() {
        val themes = allSixOfficialThemes()
        val pluginId = PluginRegistry.PLUGIN_STORIE_STUDIO
        registry.installPluginImmediate(pluginId, bridge)

        var activeTheme by mutableStateOf(themes.first())
        var activeSurface by mutableStateOf("ajustes")

        composeRule.setContent {
            val plugins by registry.plugins.collectAsState()
            MyApplicationTheme(themeConfig = activeTheme, darkTheme = false) {
                when (activeSurface) {
                    "ajustes" -> AjustesScreen(
                        currentTheme = activeTheme,
                        useLocalServer = false,
                        llmConfig = LLMConfig(),
                        availableGeminiModels = listOf("gemini-2.5-flash"),
                        isFetchingModels = false,
                        consolidatedCount = 3,
                        masteredCount = 1,
                        currentLanguage = AppLanguage.PT,
                        onApplyTheme = {},
                        onToggleUseLocalServer = {},
                        onUpdateLlmProvider = {},
                        onUpdateGeminiKey = {},
                        onSelectGeminiModel = {},
                        onRefreshGeminiModels = {},
                        onUpdateCustomLlm = { _, _, _, _ -> },
                        onUpdateOllama = { _, _ -> },
                        onExportJson = { "{}" },
                        onExportAnki = { "" },
                        onResetDatabase = {}
                    )
                    "store" -> PluginStoreScreen(
                        plugins = plugins,
                        currentTheme = activeTheme,
                        currentLanguage = AppLanguage.PT,
                        onDownloadPlugin = {},
                        onUninstallPlugin = {},
                        onOpenPlugin = {},
                        onTogglePinPlugin = {}
                    )
                    "dialog" -> ImportTextDialog(
                        theme = activeTheme,
                        onDismiss = {},
                        onExtractText = { _, _ -> }
                    )
                    "workspace" -> ActivePluginWorkspaceModal(
                        pluginId = pluginId,
                        bridge = bridge,
                        currentTheme = activeTheme,
                        onClose = {},
                        pluginRegistry = registry
                    )
                }
            }
        }

        themes.forEach { theme ->
            composeRule.runOnUiThread {
                activeTheme = theme
                activeSurface = "ajustes"
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_categories_home").assertIsDisplayed()
            composeRule.onNodeWithTag("settings_category_ai").performScrollTo().assertIsDisplayed()

            composeRule.runOnUiThread { activeSurface = "store" }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("plugin_store_screen").assertIsDisplayed()

            composeRule.runOnUiThread { activeSurface = "dialog" }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Colar Texto para Aprender").assertIsDisplayed()

            composeRule.runOnUiThread { activeSurface = "workspace" }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("active_plugin_workspace_$pluginId").assertIsDisplayed()
        }
    }

    @Test
    fun tier3_keyComposeStateAndListModelsHaveImmutableAnnotation() {
        val modelSpecs = listOf(
            "src/main/java/com/example/model/ThemeConfig.kt" to listOf("data class ThemeColors", "data class ThemeConfig"),
            "src/main/java/com/example/ui/BaseViewModel.kt" to listOf("data class GlobalUiState"),
            "src/main/java/com/example/data/llm/LLMModels.kt" to listOf("data class LLMConfig"),
            "src/main/java/com/example/data/llm/NativeLlmModels.kt" to listOf("data class NativeLlmModelSpec"),
            "src/main/java/com/example/model/WorldLanguage.kt" to listOf("data class WorldLanguage"),
            "src/main/java/com/example/data/cache/CachedLemmaItem.kt" to listOf("data class CachedLemmaItem"),
            "src/main/java/com/example/data/PluginManager.kt" to listOf("data class PluginDescriptor"),
            "src/main/java/com/example/ui/components/LexicalParetoRechartsDashboard.kt" to listOf("data class LexicalParetoData")
        )

        modelSpecs.forEach { (relPath, declarations) ->
            val file = File(relPath).let { if (it.exists()) it else File("app/$relPath") }
            assertTrue("Arquivo de modelo não encontrado: $relPath", file.exists())
            val content = file.readText()
            declarations.forEach { decl ->
                val pattern = Regex("@Immutable\\s+(?:public\\s+|internal\\s+)?$decl")
                assertTrue(
                    "Modelo '$decl' em '$relPath' deve possuir anotação @Immutable (AGENTS.md #7)",
                    pattern.containsMatchIn(content)
                )
            }
        }
    }
}

/**
 * Tier 2 (Narrow Viewport 360dp x 800dp): Garante que nenhum alvo WCAG 48dp ou layout trunque/oculte horizontalmente.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class NarrowViewport360dpAccessibilityTest {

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

    @Test
    fun tier2_narrow360dp_ajustesTabsAndCardsFitWithoutTruncationOrSub48dpTargets() {
        composeRule.setContent {
            var llmConfig by remember { mutableStateOf(LLMConfig(provider = LLMProvider.GEMINI)) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = llmConfig,
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 5,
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

        // Verifica categorias & sub-telas em 360dp sem clipping e >= 48dp (ADR 0038)
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("save_gemini_key_btn").performScrollTo(),
            "360dp.save_gemini_key_btn"
        )
        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithTag("save_gemini_key_btn"),
            "360dp.save_gemini_key_btn"
        )
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_category_languages").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_add_language_drawer_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("add_builtin_lang_it").performScrollTo(),
            "360dp.add_builtin_lang_it"
        )
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()

        // Entra em Inteligência Artificial e Dados em 360dp e valida >= 48dp sem clipping horizontal
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("ai_test_connection_btn").performScrollTo(),
            "360dp.ai_test_connection_btn"
        )
        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithTag("ai_test_connection_btn"),
            "360dp.ai_test_connection_btn"
        )
        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithTag("open_native_catalog_btn").performScrollTo(),
            "360dp.open_native_catalog_btn"
        )
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_data").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("data_export_action_btn").performScrollTo(),
            "360dp.data_export_action_btn"
        )
        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithTag("data_export_action_btn"),
            "360dp.data_export_action_btn"
        )
    }

    @Test
    fun tier2_narrow360dp_pluginStoreAndImportDialogFitWithoutOcclusionOrSub48dpTargets() {
        val pluginId = PluginRegistry.PLUGIN_STORIE_STUDIO
        registry.installPluginImmediate(pluginId, bridge)

        var showImportDialog by mutableStateOf(false)

        composeRule.setContent {
            val plugins by registry.plugins.collectAsState()
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                PluginStoreScreen(
                    plugins = plugins,
                    currentTheme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDownloadPlugin = {},
                    onUninstallPlugin = {},
                    onOpenPlugin = {},
                    onTogglePinPlugin = {}
                )
                if (showImportDialog) {
                    ImportTextDialog(
                        theme = ThemeConfig.Default,
                        onDismiss = { showImportDialog = false },
                        onExtractText = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithTag("plugin_filter_ALL"),
            "360dp.plugin_filter_ALL"
        )
        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithTag("plugin_filter_INSTALLED"),
            "360dp.plugin_filter_INSTALLED"
        )
        PluginStoreFilter.entries.forEach { filter ->
            val filterNode = composeRule.onNodeWithTag("plugin_filter_${filter.name}").performScrollTo()
            composeRule.assertTouchTargetMin48dp(filterNode, "360dp.plugin_filter_${filter.name}")
        }
        composeRule.onNodeWithTag("plugin_catalog_list")
            .performScrollToNode(hasTestTag("plugin_card_$pluginId"))
        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithTag("plugin_card_$pluginId"),
            "360dp.plugin_card_$pluginId"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithTag("button_open_plugin_$pluginId").performScrollTo(),
            "360dp.button_open_plugin_$pluginId"
        )

        // Verifica ImportTextDialog em 360dp
        composeRule.runOnUiThread { showImportDialog = true }
        composeRule.waitForIdle()
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithContentDescription("Fechar"),
            "360dp.ImportTextDialog.Fechar",
            checkWidthAlso = true
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithText("Colar"),
            "360dp.ImportTextDialog.Colar"
        )
        composeRule.assertTouchTargetMin48dp(
            composeRule.onNodeWithText("Processar Texto"),
            "360dp.ImportTextDialog.Processar"
        )
        composeRule.assertFitsHorizontallyInViewport(
            composeRule.onNodeWithText("Processar Texto"),
            "360dp.ImportTextDialog.Processar"
        )
        composeRule.runOnUiThread { showImportDialog = false }
        composeRule.waitForIdle()
    }
}
