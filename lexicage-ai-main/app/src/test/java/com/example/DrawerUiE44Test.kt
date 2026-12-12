package com.example

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.data.AppLanguage
import com.example.data.local.Conversa
import com.example.model.ThemeConfig
import com.example.ui.LexiTopBar
import com.example.ui.TopBarMode
import com.example.ui.components.LexiNavigationDrawerContent
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DrawerUiPhoneE44Test {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleConversas = listOf(
        Conversa(id = "c1", titulo = "Viagem à Sicília", isPinned = true, targetLanguage = "it", primaryDocumentId = "doc_1", mode = "DOCUMENT_STUDY"),
        Conversa(id = "c2", titulo = "Café da manhã em Paris", isPinned = false, targetLanguage = "fr", mode = "FREE_CHAT"),
        Conversa(id = "c3", titulo = "Gramática de verbos", isPinned = false, targetLanguage = "it", mode = "FREE_CHAT")
    )

    @Test
    fun drawerNavigation_searchFilterRenamePinDelete_and48dpTargets_workOn412dp() {
        var activeTab by mutableStateOf(1)
        var selectedId by mutableStateOf("c1")
        var renamedPair by mutableStateOf<Pair<String, String>?>(null)
        var pinnedPair by mutableStateOf<Pair<String, Boolean>?>(null)
        var deletedId by mutableStateOf<String?>(null)
        var createdNew by mutableStateOf(false)
        var queryState by mutableStateOf("")

        composeRule.setContent {
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
            val scope = rememberCoroutineScope()
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.testTag("lexi_navigation_drawer")
                        ) {
                            LexiNavigationDrawerContent(
                                theme = ThemeConfig.Default,
                                currentLanguage = AppLanguage.PT,
                                activeTab = activeTab,
                                conversas = sampleConversas,
                                activeConversaId = selectedId,
                                searchQuery = queryState,
                                searchResultIds = if (queryState.isBlank()) null else sampleConversas.filter {
                                    it.titulo.contains(queryState, ignoreCase = true)
                                }.map { it.id },
                                isPermanentMode = false,
                                useCanonicalTabTags = true,
                                onSearchQueryChange = { queryState = it },
                                onClearSearch = { queryState = "" },
                                onCollapseDrawer = {},
                                onNewFreeConversa = {
                                    createdNew = true
                                    scope.launch { drawerState.close() }
                                },
                                onSelectTab = {
                                    activeTab = it
                                    scope.launch { drawerState.close() }
                                },
                                onSelectConversa = {
                                    selectedId = it
                                    scope.launch { drawerState.close() }
                                },
                                onRenameConversa = { id, title -> renamedPair = id to title },
                                onTogglePinConversa = { id, pin -> pinnedPair = id to pin },
                                onDeleteConversa = { deletedId = it }
                            )
                        }
                    }
                ) {
                    LexiTopBar(
                        activeDocName = "Il Gattopardo",
                        solidCoverage = 35.0,
                        todayCoverage = 10.0,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onImportDocClick = {},
                        mode = TopBarMode.COMPACT,
                        contextTitle = "Conversa",
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Hambúrguer >= 48dp e abre o drawer
        val burger = composeRule.onNodeWithTag("chat_sessions_button")
        burger.assertIsDisplayed()
        assertTrue(burger.getUnclippedBoundsInRoot().height >= 47.9.dp)
        burger.performClick()
        composeRule.waitForIdle()

        // Alvos principais >= 48dp (incluindo tab_button_* no drawer).
        // P13: drawer = histórico; Biblioteca (tab_button_lexico), cabeçalho Conversas
        // (tab_button_conversa) e avatar Você (tab_button_ajustes). Escrita virou sub-aba da
        // Biblioteca; a loja de plugins fica no "Todos" da faixa de plugins (recolhida por padrão).
        listOf(
            "chat_new_free_session_btn",
            "tab_button_lexico",
            "drawer_plugins_expand_toggle",
            "tab_button_conversa",
            "tab_button_ajustes",
            "drawer_filter_button",
            "drawer_search_toggle"
        ).forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            assertTrue("$tag < 48dp", node.getUnclippedBoundsInRoot().height >= 47.9.dp)
        }
        // A loja de plugins (tab_button_plugins) aparece ao expandir a faixa de plugins.
        composeRule.onNodeWithTag("drawer_plugins_expand_toggle").performClick()
        composeRule.waitForIdle()
        val pluginsStoreNode = composeRule.onNodeWithTag("tab_button_plugins")
        pluginsStoreNode.assertIsDisplayed()
        assertTrue("tab_button_plugins < 48dp", pluginsStoreNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithTag("drawer_plugins_expand_toggle").performClick()
        composeRule.waitForIdle()

        // Busca com resultado vazio e limpeza
        composeRule.onNodeWithTag("drawer_search_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("xyz_inexistente")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_search_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_close").performClick()
        composeRule.waitForIdle()

        // Filtro por Fixadas + limpar
        composeRule.onNodeWithTag("drawer_filter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_filter_option_pinned").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_item_c1").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_session_item_c2").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_filter_clear").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_item_c2").assertIsDisplayed()

        // Menu ⋮ -> Renomear
        composeRule.onNodeWithTag("chat_session_menu_c2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_rename_c2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_rename_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_rename_input").performTextInput(" Novo")
        composeRule.onNodeWithTag("drawer_rename_confirm_btn").performClick()
        composeRule.waitForIdle()
        assertEquals("c2", renamedPair?.first)

        // Menu ⋮ -> Fixar
        composeRule.onNodeWithTag("chat_session_menu_c2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_pin_c2").performClick()
        composeRule.waitForIdle()
        assertEquals("c2" to true, pinnedPair)

        // Menu ⋮ -> Excluir com confirmação
        composeRule.onNodeWithTag("chat_session_menu_c3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_delete_c3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_delete_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_delete_confirm_btn").performClick()
        composeRule.waitForIdle()
        assertEquals("c3", deletedId)

        // Navegação para Léxico e Nova conversa
        composeRule.onNodeWithTag("tab_button_lexico").performClick()
        composeRule.waitForIdle()
        assertEquals(0, activeTab)

        burger.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_new_free_session_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(createdNew)
    }

    @Test
    fun drawerRendersAcrossAllSixThemes() {
        val themes = listOf(
            ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_SAGE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON)
        )
        var activeTheme by mutableStateOf(themes.first())

        composeRule.setContent {
            MyApplicationTheme(themeConfig = activeTheme) {
                Surface(color = activeTheme.colors.surface) {
                    LexiNavigationDrawerContent(
                        theme = activeTheme,
                        currentLanguage = AppLanguage.PT,
                        activeTab = 1,
                        conversas = sampleConversas.take(1),
                        activeConversaId = "c1",
                        searchQuery = "",
                        searchResultIds = null,
                        isPermanentMode = true,
                        onSearchQueryChange = {},
                        onClearSearch = {},
                        onCollapseDrawer = {},
                        onNewFreeConversa = {},
                        onSelectTab = {},
                        onSelectConversa = {},
                        onRenameConversa = { _, _ -> },
                        onTogglePinConversa = { _, _ -> },
                        onDeleteConversa = {}
                    )
                }
            }
        }
        themes.forEach { t ->
            activeTheme = t
            composeRule.waitForIdle()
            composeRule.onNodeWithText("LexiCage AI").assertIsDisplayed()
            // Só 1 conversa -> menu não deve oferecer exclusão
            composeRule.onNodeWithTag("chat_session_menu_c1").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("chat_session_delete_c1").assertDoesNotExist()
            composeRule.onAllNodes(isRoot()).onFirst()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class DrawerUiCompact360E44Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun topBarHamburger_andDrawer_fitCleanlyOn360dp() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexiTopBar(
                    activeDocName = "Il Gattopardo",
                    solidCoverage = 40.0,
                    todayCoverage = 5.0,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onImportDocClick = {},
                    mode = TopBarMode.FULL,
                    onOpenDrawer = {}
                )
            }
        }
        composeRule.waitForIdle()
        val burgerBounds = composeRule.onNodeWithTag("chat_sessions_button").getUnclippedBoundsInRoot()
        val topBarBounds = composeRule.onNodeWithTag("global_top_bar").getUnclippedBoundsInRoot()
        assertTrue(burgerBounds.height >= 47.9.dp)
        assertTrue(burgerBounds.right <= topBarBounds.right)
        assertTrue(topBarBounds.right <= 360.dp)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w900dp-h600dp-mdpi")
class DrawerUiTabletE44Test {

    @get:Rule
    val activityRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun tabletWideScreen_showsPermanentDrawerAndCollapsesPersistently() {
        activityRule.waitForIdle()

        // Painel permanente visível em >= 840dp, Bottom Dock oculto e hambúrguer oculto enquanto expandido
        activityRule.onNodeWithTag("lexi_navigation_drawer").assertIsDisplayed()
        activityRule.onNodeWithTag("lexi_bottom_dock_container").assertDoesNotExist()
        activityRule.onNodeWithTag("drawer_collapse_button").assertIsDisplayed()
        activityRule.onNodeWithTag("chat_sessions_button").assertDoesNotExist()

        // Recolher revela o hambúrguer na TopBar
        activityRule.onNodeWithTag("drawer_collapse_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("lexi_navigation_drawer").assertDoesNotExist()
        activityRule.onNodeWithTag("chat_sessions_button").assertIsDisplayed()

        // Expandir novamente restaura painel permanente
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("lexi_navigation_drawer").assertIsDisplayed()

        // Ao abrir uma categoria de Ajustes, o drawer permanente continua coerente e navegavel
        activityRule.onNodeWithTag("tab_button_ajustes").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("ai_test_connection_btn").assertExists()
    }
}
