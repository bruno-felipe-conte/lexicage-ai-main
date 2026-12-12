package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.PluginRegistry
import com.example.model.FSRSCard
import com.example.model.FSRSStudyMode
import com.example.model.LemmaItem
import com.example.model.PluginLaunchContext
import com.example.model.Tier
import com.example.model.requiresRealTranslation
import com.example.ui.screens.plugins.buildScenariosFromLemmas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fase 3 do relatório de análise completa (2026-12-12): "plugins integrados".
 * - PL2: cards placeholder (tradução = palavra) saem dos modos Reverso/Contexto/Escrita.
 * - PL4a: contexto de lançamento (conversa/documentos) viaja com o workspace do plugin.
 * - PL6: Dialoghi não coloca a resposta certa sempre na opção 0.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase3PluginsIntegradosTest {

    private fun card(lemma: String, translation: String, example: String = "Una frase con $lemma.") = FSRSCard(
        id = "c_$lemma",
        lemma = lemma,
        translation = translation,
        pos = "Nome",
        ipa = "",
        exampleSentence = example,
        exampleTranslation = "",
        culturalNote = ""
    )

    @Test
    fun pl2_placeholderCardsAreDetectedAndOnlyAnswerRevealingModesRequireRealTranslation() {
        assertTrue(card("casa", "casa").isPlaceholderTranslation)
        assertTrue(card("casa", "Casa ").isPlaceholderTranslation)
        assertTrue(card("casa", "").isPlaceholderTranslation)
        assertTrue(card("casa", "house", example = "Praticar o termo 'casa'.").isPlaceholderTranslation)
        assertFalse(card("casa", "house").isPlaceholderTranslation)

        assertTrue(FSRSStudyMode.REVERSE.requiresRealTranslation)
        assertTrue(FSRSStudyMode.CONTEXT.requiresRealTranslation)
        assertTrue(FSRSStudyMode.SPELLING.requiresRealTranslation)
        assertFalse(FSRSStudyMode.NORMAL.requiresRealTranslation)
        assertFalse(FSRSStudyMode.LISTENING.requiresRealTranslation)
        assertFalse(FSRSStudyMode.MIXED.requiresRealTranslation)
    }

    @Test
    fun pl4a_launchContextTravelsWithWorkspaceAndIsClearedOnClose() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val registry = PluginRegistry.getInstance(context)
        val wasInstalled = registry.plugins.value.firstOrNull { it.id == PluginRegistry.PLUGIN_FLASHCARDS }?.isInstalled == true
        registry.installPluginImmediate(PluginRegistry.PLUGIN_FLASHCARDS)
        try {
        val launch = PluginLaunchContext(
            conversaId = "conv-1",
            documentIds = setOf("doc-a", "doc-b"),
            documentTitle = "Il Gattopardo"
        )
        registry.openPluginWorkspace(PluginRegistry.PLUGIN_FLASHCARDS, launch)
        assertEquals(PluginRegistry.PLUGIN_FLASHCARDS, registry.activePluginWorkspaceId.value)
        assertEquals(launch, registry.launchContext.value)
        assertTrue(registry.launchContext.value!!.hasDocuments)

        registry.closePluginWorkspace()
        assertNull(registry.activePluginWorkspaceId.value)
        assertNull(registry.launchContext.value)

        // Abertura sem contexto (Loja, top bar) não herda o contexto anterior.
        registry.openPluginWorkspace(PluginRegistry.PLUGIN_FLASHCARDS)
        assertNull(registry.launchContext.value)
        registry.closePluginWorkspace()
        } finally {
            // PluginRegistry persiste em SharedPreferences entre testes (AGENTS.md): restaurar estado.
            if (!wasInstalled) registry.uninstallPlugin(PluginRegistry.PLUGIN_FLASHCARDS)
        }
    }

    @Test
    fun pl6_dialoghiCorrectOptionIsNotAlwaysIndexZeroButStillPointsToRightAnswer() {
        fun lemma(w: String) = LemmaItem(
            id = "l_$w", lemma = w, pos = "Nome", translation = "t", textShare = 1.0, globalUtility = 50,
            priorityScore = 10.0, tier = Tier.ESSENTIAL, retentionState = 0, variations = emptyList(),
            exampleSentence = ""
        )
        val wordSets = listOf(
            listOf("casa", "libro", "gatto"), listOf("pane", "vino", "mare"), listOf("sole", "luna", "cielo"),
            listOf("amore", "tempo", "vita"), listOf("strada", "porta", "finestra"), listOf("acqua", "fuoco", "terra")
        )
        var sawNonZero = false
        for (words in wordSets) {
            val scenario = buildScenariosFromLemmas(words.map { lemma(it) }).first()
            val challenge = scenario.turni.first { it.challengeOptions.isNotEmpty() }
            val expectedCorrect = com.example.core.language.LanguageCatalog.dialogueLinesFor(
                com.example.data.language.LanguagePresetRegistry.forCode(null).isoCode, words[0], words[1], words[2]
            )[3]
            assertEquals(expectedCorrect, challenge.challengeOptions[challenge.correctOptionIndex])
            if (challenge.correctOptionIndex != 0) sawNonZero = true
        }
        assertTrue("em 6 cenários a resposta certa deve variar de posição", sawNonZero)
    }
}
