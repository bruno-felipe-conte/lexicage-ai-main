package com.example

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.DrawerPluginsLayout
import com.example.data.InstallState
import com.example.data.PluginCategory
import com.example.data.PluginDescriptor
import com.example.data.UiPreferencesRepository
import com.example.data.language.UserLanguagesState
import com.example.data.llm.LLMConfig
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.ajustes.SettingsCategory
import com.example.ui.ajustes.StudyLanguagesManagerCard
import com.example.ui.components.ImportTextDialog
import com.example.ui.components.LexiNavigationDrawerContent
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class LanguageAndDrawerLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("lexicage_ui_prefs", Application.MODE_PRIVATE).edit().clear().commit()
    }

    private fun fakePlugin(id: String, title: String, pinned: Boolean = false): PluginDescriptor =
        PluginDescriptor(
            id = id,
            namePt = title,
            shortBadgePt = title,
            descriptionPt = title,
            iconGlyph = "🔌",
            category = PluginCategory.STUDY_TOOL,
            version = "1.0.0",
            sizeKb = 64,
            permissions = emptySet(),
            installState = InstallState.INSTALLED,
            isPinnedToTopBar = pinned
        )

    @Test
    fun uiPreferences_drawerPluginsLayout_defaultsToExpandableDrawer_andPersistsAllModes() {
        assertEquals(DrawerPluginsLayout.EXPANDABLE_DRAWER, UiPreferencesRepository.loadDrawerPluginsLayout(app))

        DrawerPluginsLayout.entries.forEach { mode ->
            UiPreferencesRepository.saveDrawerPluginsLayout(app, mode)
            assertEquals(mode, UiPreferencesRepository.loadDrawerPluginsLayout(app))
        }
    }

    @Test
    fun navigationDrawer_pluginsSection_supportsExpandableHorizontalAndVerticalModes() {
        val plugins = listOf(
            fakePlugin("p1", "Plugin Um", pinned = true),
            fakePlugin("p2", "Plugin Dois", pinned = true),
            fakePlugin("p3", "Plugin Três", pinned = false)
        )
        var layout by mutableStateOf(DrawerPluginsLayout.EXPANDABLE_DRAWER)
        var openedPluginId: String? = null
        var openedStoreCount = 0

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Surface(color = ThemeConfig.Default.colors.surface) {
                    LexiNavigationDrawerContent(
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        activeTab = 1,
                        conversas = emptyList(),
                        activeConversaId = "",
                        searchQuery = "",
                        searchResultIds = null,
                        isPermanentMode = true,
                        useCanonicalTabTags = true,
                        onSearchQueryChange = {},
                        onClearSearch = {},
                        onCollapseDrawer = {},
                        onNewFreeConversa = {},
                        onSelectTab = {},
                        onSelectConversa = {},
                        onRenameConversa = { _, _ -> },
                        onTogglePinConversa = { _, _ -> },
                        onDeleteConversa = {},
                        installedPlugins = plugins,
                        pluginsLayout = layout,
                        onOpenPlugin = { openedPluginId = it },
                        onOpenPluginStore = { openedStoreCount++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. EXPANDABLE_DRAWER inicia recolhida, expande ao tocar e fecha ao selecionar
        val expandToggle = composeRule.onNodeWithTag("drawer_plugins_expand_toggle")
        expandToggle.assertIsDisplayed()
        assertTrue(expandToggle.getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onAllNodesWithTag("drawer_plugin_item_p1").let { nodes ->
            assertEquals(0, nodes.fetchSemanticsNodes().size)
        }

        expandToggle.performClick()
        composeRule.waitForIdle()
        val p1Expanded = composeRule.onNodeWithTag("drawer_plugin_item_p1")
        p1Expanded.assertIsDisplayed()
        assertTrue(p1Expanded.getUnclippedBoundsInRoot().height >= 47.9.dp)
        p1Expanded.performClick()
        composeRule.waitForIdle()
        assertEquals("p1", openedPluginId)

        // 2. HORIZONTAL_SCROLL exibe na faixa horizontal diretamente
        composeRule.runOnUiThread { layout = DrawerPluginsLayout.HORIZONTAL_SCROLL }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_plugin_item_p2").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_plugins_strip")
            .performScrollToNode(hasTestTag("tab_button_plugins"))
        composeRule.onNodeWithTag("tab_button_plugins").performClick()
        composeRule.waitForIdle()
        assertEquals(1, openedStoreCount)

        // 3. VERTICAL_SCROLL exibe lista vertical rolável com itens >= 48dp
        composeRule.runOnUiThread { layout = DrawerPluginsLayout.VERTICAL_SCROLL }
        composeRule.waitForIdle()
        val p1Vertical = composeRule.onNodeWithTag("drawer_plugin_item_p1")
        p1Vertical.assertIsDisplayed()
        assertTrue(p1Vertical.getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithTag("drawer_plugins_strip")
            .performScrollToNode(hasTestTag("tab_button_plugins"))
        composeRule.onNodeWithTag("tab_button_plugins").performClick()
        composeRule.waitForIdle()
        assertEquals(2, openedStoreCount)
    }

    @Test
    fun ajustesAppearance_selectsAllThreeDrawerPluginsLayouts() {
        var currentLayout by mutableStateOf(DrawerPluginsLayout.EXPANDABLE_DRAWER)
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = LLMConfig(),
                    availableGeminiModels = emptyList(),
                    isFetchingModels = false,
                    consolidatedCount = 0,
                    masteredCount = 0,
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
                    onResetDatabase = {},
                    initialCategory = SettingsCategory.APPEARANCE,
                    drawerPluginsLayout = currentLayout,
                    onSetDrawerPluginsLayout = { currentLayout = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("drawer_plugins_layout_section").performScrollTo().assertIsDisplayed()

        listOf(
            "drawer_plugins_layout_horizontal_btn" to DrawerPluginsLayout.HORIZONTAL_SCROLL,
            "drawer_plugins_layout_vertical_btn" to DrawerPluginsLayout.VERTICAL_SCROLL,
            "drawer_plugins_layout_expandable_btn" to DrawerPluginsLayout.EXPANDABLE_DRAWER
        ).forEach { (tag, expected) ->
            val btn = composeRule.onNodeWithTag(tag).performScrollTo()
            btn.assertIsDisplayed()
            assertTrue("$tag deve ter alvo >= 48dp", btn.getUnclippedBoundsInRoot().height >= 47.9.dp)
            btn.performClick()
            composeRule.waitForIdle()
            assertEquals(expected, currentLayout)
        }
    }

    @Test
    fun languageDrawerSelector_expandsSelectsAndCollapses_inStudyManagerAndImportTextDialog() {
        var addedLanguage: String? = null
        var activatedLanguage: String? = null
        var importedPair: Pair<String, String?>? = null
        var showImport by mutableStateOf(false)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                if (!showImport) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        StudyLanguagesManagerCard(
                            currentTheme = ThemeConfig.Default,
                            userLanguagesState = UserLanguagesState(
                                addedLanguageCodes = listOf("it-IT", "en-US"),
                                activeLanguageCode = "it-IT"
                            ),
                            onAddStudyLanguage = { addedLanguage = it },
                            onSelectActiveStudyLanguage = { activatedLanguage = it },
                            onRemoveStudyLanguage = { _, _ -> },
                            onSaveCustomStudyLanguage = { _, _, _, _, _, _ ->
                                Result.failure(UnsupportedOperationException())
                            },
                            onGenerateCustomLanguageDirective = { _, _, _ -> }
                        )
                    }
                } else {
                    ImportTextDialog(
                        theme = ThemeConfig.Default,
                        onDismiss = {},
                        onExtractText = { _, _ -> },
                        targetLanguage = null,
                        onExtractTextWithLanguage = { title, _, lang ->
                            importedPair = title to lang
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Gaveta de idiomas ativos começa recolhida
        assertEquals(0, composeRule.onAllNodesWithTag("study_lang_select_en").fetchSemanticsNodes().size)
        val activeToggle = composeRule.onNodeWithTag("study_active_language_drawer_toggle")
        activeToggle.assertIsDisplayed()
        assertTrue(activeToggle.getUnclippedBoundsInRoot().height >= 47.9.dp)

        activeToggle.performClick()
        composeRule.waitForIdle()
        val selectEn = composeRule.onNodeWithTag("study_lang_select_en").performScrollTo()
        assertTrue(selectEn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        selectEn.performClick()
        composeRule.waitForIdle()
        assertEquals("en-US", activatedLanguage)
        // Recolhe após selecionar
        assertEquals(0, composeRule.onAllNodesWithTag("study_lang_select_en").fetchSemanticsNodes().size)

        // Gaveta de adicionar idioma começa recolhida e seleciona idioma
        assertEquals(0, composeRule.onAllNodesWithTag("add_builtin_lang_es").fetchSemanticsNodes().size)
        val addToggle = composeRule.onNodeWithTag("study_add_language_drawer_toggle").performScrollTo()
        addToggle.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_builtin_lang_es").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("es-ES", addedLanguage)
        assertEquals(0, composeRule.onAllNodesWithTag("add_builtin_lang_es").fetchSemanticsNodes().size)

        // ImportTextDialog também usa gaveta expansível de idioma
        composeRule.runOnUiThread { showImport = true }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("import_lang_chip_fr").fetchSemanticsNodes().size)
        val importToggle = composeRule.onNodeWithTag("import_lang_drawer_toggle").performScrollTo()
        assertTrue(importToggle.getUnclippedBoundsInRoot().height >= 47.9.dp)
        importToggle.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_lang_chip_fr").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("import_lang_chip_fr").fetchSemanticsNodes().size)
    }
}
