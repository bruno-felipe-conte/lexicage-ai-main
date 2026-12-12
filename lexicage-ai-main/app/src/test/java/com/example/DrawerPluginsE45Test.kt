package com.example

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.data.AppLanguage
import com.example.data.DrawerPluginsLayout
import com.example.data.InstallState
import com.example.data.PluginCategory
import com.example.data.PluginDescriptor
import com.example.data.local.Conversa
import com.example.model.ThemeConfig
import com.example.ui.components.LexiNavigationDrawerContent
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DrawerPluginsE45Test {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleConversas = listOf(
        Conversa(id = "c1", titulo = "Conversa Italiana", targetLanguage = "it")
    )

    private fun fakePlugin(id: String, title: String, pinned: Boolean): PluginDescriptor =
        PluginDescriptor(
            id = id,
            namePt = title,
            shortBadgePt = id,
            descriptionPt = "Desc",
            iconGlyph = "✦",
            category = PluginCategory.STUDY_TOOL,
            version = "1.0.0",
            sizeKb = 100,
            permissions = emptySet(),
            installState = InstallState.INSTALLED,
            isPinnedToTopBar = pinned
        )

    @Test
    fun noInstalledPlugins_showsExploreOnly_andInvokesStoreCallback() {
        var openedStore = false
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Surface(color = ThemeConfig.Default.colors.surface) {
                    LexiNavigationDrawerContent(
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        activeTab = 1,
                        conversas = sampleConversas,
                        activeConversaId = "c1",
                        searchQuery = "",
                        searchResultIds = null,
                        isPermanentMode = true,
                        useCanonicalTabTags = false,
                        onSearchQueryChange = {},
                        onClearSearch = {},
                        onCollapseDrawer = {},
                        onNewFreeConversa = {},
                        onSelectTab = {},
                        onSelectConversa = {},
                        onRenameConversa = { _, _ -> },
                        onTogglePinConversa = { _, _ -> },
                        onDeleteConversa = {},
                        installedPlugins = emptyList(),
                        pluginsLayout = DrawerPluginsLayout.HORIZONTAL_SCROLL,
                        onOpenPluginStore = { openedStore = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val exploreNode = composeRule.onNodeWithTag("drawer_tab_plugins")
        exploreNode.assertIsDisplayed()
        assertTrue(exploreNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithText("Todos").assertIsDisplayed()

        exploreNode.performClick()
        composeRule.waitForIdle()
        assertTrue(openedStore)
    }

    @Test
    fun sevenInstalledPlugins_showsPinnedFirstMaxFive_andVerTodos7_with48dpTargets() {
        val plugins = listOf(
            fakePlugin("a_unpinned", "A Unpinned", pinned = false),
            fakePlugin("b_unpinned", "B Unpinned", pinned = false),
            fakePlugin("c_unpinned", "C Unpinned", pinned = false),
            fakePlugin("d_pinned", "D Fixado", pinned = true),
            fakePlugin("e_unpinned", "E Unpinned", pinned = false),
            fakePlugin("f_pinned", "F Fixado", pinned = true),
            fakePlugin("g_unpinned", "G Unpinned", pinned = false)
        )
        var openedPluginId: String? = null
        var openedStore = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Surface(color = ThemeConfig.Default.colors.surface) {
                    LexiNavigationDrawerContent(
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        activeTab = 1,
                        conversas = sampleConversas,
                        activeConversaId = "c1",
                        searchQuery = "",
                        searchResultIds = null,
                        isPermanentMode = true,
                        useCanonicalTabTags = false,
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
                        activePluginId = "d_pinned",
                        pluginsLayout = DrawerPluginsLayout.HORIZONTAL_SCROLL,
                        onOpenPlugin = { openedPluginId = it },
                        onOpenPluginStore = { openedStore = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val dNode = composeRule.onNodeWithTag("drawer_plugin_item_d_pinned")
        val fNode = composeRule.onNodeWithTag("drawer_plugin_item_f_pinned")
        dNode.assertIsDisplayed()
        fNode.assertIsDisplayed()
        assertTrue(dNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(fNode.getUnclippedBoundsInRoot().height >= 47.9.dp)

        // 5 itens no máximo na faixa horizontal (2 fixados + a, b, c; e/g ficam fora)
        val strip = composeRule.onNodeWithTag("drawer_plugins_strip")
        strip.performScrollToNode(hasTestTag("drawer_plugin_item_a_unpinned"))
        composeRule.onNodeWithTag("drawer_plugin_item_a_unpinned").assertExists()
        strip.performScrollToNode(hasTestTag("drawer_plugin_item_b_unpinned"))
        composeRule.onNodeWithTag("drawer_plugin_item_b_unpinned").assertExists()
        strip.performScrollToNode(hasTestTag("drawer_plugin_item_c_unpinned"))
        composeRule.onNodeWithTag("drawer_plugin_item_c_unpinned").assertExists()
        composeRule.onNodeWithTag("drawer_plugin_item_e_unpinned").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_plugin_item_g_unpinned").assertDoesNotExist()

        strip.performScrollToNode(hasTestTag("drawer_tab_plugins"))
        val seeAll = composeRule.onNodeWithTag("drawer_tab_plugins")
        seeAll.assertIsDisplayed()
        assertTrue(seeAll.getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithText("Todos").assertIsDisplayed()

        strip.performScrollToNode(hasTestTag("drawer_plugin_item_f_pinned"))
        fNode.performClick()
        composeRule.waitForIdle()
        assertEquals("f_pinned", openedPluginId)

        strip.performScrollToNode(hasTestTag("drawer_tab_plugins"))
        seeAll.performClick()
        composeRule.waitForIdle()
        assertTrue(openedStore)
    }
}
