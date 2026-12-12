package com.example

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.data.plugins.ObsidianSyncResult
import com.example.data.plugins.ObsidianVaultExporter
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.model.VariationItem
import com.example.ui.screens.plugins.ObsidianVaultSyncWorkspace
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ObsidianVaultSyncE25Test {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLemmas(): List<LemmaItem> {
        val l1 = LemmaItem(
            id = "lem_1",
            lemma = "viaggio",
            pos = "NOUN",
            translation = "viagem",
            textShare = 1.2,
            globalUtility = 4500,
            priorityScore = 95.0,
            tier = Tier.ESSENTIAL,
            retentionState = 2,
            variations = listOf(VariationItem("viaggio", 5), VariationItem("viaggi", 2)),
            exampleSentence = "Nel mezzo del cammin di nostra vita."
        )
        val l2 = LemmaItem(
            id = "lem_2",
            lemma = "selva",
            pos = "NOUN",
            translation = "floresta",
            textShare = 0.8,
            globalUtility = 3200,
            priorityScore = 88.0,
            tier = Tier.NICHE,
            retentionState = 3,
            variations = listOf(VariationItem("selva", 3)),
            exampleSentence = "Mi ritrovai per una selva oscura."
        )
        return listOf(l1, l2)
    }

    @Test
    fun buildAtomicNoteContent_includesManagedMarkerYamlMetadataAndWikilinks() {
        val lemmas = sampleLemmas()
        val note = ObsidianVaultExporter.buildAtomicNoteContent(lemmas[0], lemmas)

        assertTrue("Deve conter a chave de gerenciamento LexiCage", note.contains(ObsidianVaultExporter.LEXICAGE_MANAGED_KEY))
        assertTrue("Deve conter o lema no frontmatter", note.contains("lemma: \"viaggio\""))
        assertTrue("Deve conter estágio 3+2", note.contains("stage_3plus2: 2"))
        assertTrue("Deve conter tier de Pareto", note.contains("pareto_tier: ESSENTIAL"))
        assertTrue("Deve conter título com wikilink", note.contains("# [[viaggio]]"))
        assertTrue("Deve conter tradução", note.contains("Tradução: viagem"))
        assertTrue("Deve conter wikilink para lema relacionado", note.contains("[[selva]]"))
    }

    @Test
    fun isLexiCageManagedNote_detectsManagedVsManualUserNotes() {
        val managedNote = """
            ---
            lemma: "tempo"
            lexicage_managed: true
            stage_3plus2: 1
            ---
            # [[tempo]]
        """.trimIndent()

        val manualUserNote = """
            ---
            title: Minhas anotações pessoais sobre a Divina Commedia
            tags: [filosofia, poesia]
            ---
            # Anotação Manual
            Este arquivo foi escrito à mão pelo usuário e não deve ser apagado.
        """.trimIndent()

        assertTrue(ObsidianVaultExporter.isLexiCageManagedNote(managedNote))
        assertFalse(ObsidianVaultExporter.isLexiCageManagedNote(manualUserNote))
    }

    @Test
    fun sanitizeFilename_replacesUnsafeCharactersAndPreventsTraversal() {
        assertEquals("viaggio", ObsidianVaultExporter.sanitizeFilename("viaggio"))
        assertEquals("c_est_la_vie", ObsidianVaultExporter.sanitizeFilename("c'est/la:vie*?"))
        assertEquals("nota", ObsidianVaultExporter.sanitizeFilename("   "))
        val sanitizedTraversal = ObsidianVaultExporter.sanitizeFilename("../../etc/passwd")
        assertFalse("Não deve conter '..'", sanitizedTraversal.contains(".."))
        assertFalse("Não deve conter '/'", sanitizedTraversal.contains("/"))
        assertTrue(sanitizedTraversal.contains("etc_passwd"))
    }

    @Test
    fun pluginDescriptor_graduatesObsidianVaultSyncFromExperimental() {
        val descriptor = PluginRegistry.DEFAULT_CATALOG.firstOrNull { it.id == PluginRegistry.PLUGIN_OBSIDIAN_VAULT }

        assertNotNull("Plugin Obsidian Vault deve estar cadastrado no catálogo", descriptor)
        assertEquals("2.0.0", descriptor!!.version)
        assertFalse("Obsidian Vault deve estar graduado (isExperimental = false)", descriptor.isExperimental)
    }

    @Test
    fun workspaceUI_rendersRequiredControlsWithWcagTouchTargets() {
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            obsidianVaultUri = "content://com.android.externalstorage.documents/tree/primary%3AObsidian"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ObsidianVaultSyncWorkspace(
                    bridge = bridge,
                    currentTheme = ThemeConfig.Default
                )
            }
        }

        // Verifica renderização e alvos >= 48dp (WCAG 2.2 AA)
        composeRule.onNodeWithTag("button_pick_obsidian_vault")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("button_saf_export_obsidian")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("button_sync_obsidian_vault")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule
                .onAllNodesWithText("Erro no sync SAF", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitForIdle()
    }
}
