package com.example

import com.example.data.PluginRegistry
import com.example.data.language.LanguagePresetRegistry
import com.example.model.LemmaItem
import com.example.model.Tier
import com.example.ui.screens.plugins.buildScenariosFromLemmas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes da Etapa 21 (ADR 0020):
 * - Metadados orientados a dados no PluginRegistry (isCuratedItalianOnly e isExperimental I-08).
 * - DialoghiContextualWorkspace adapta cenários ao idioma ativo da sessão (en, es, fr, it).
 */
class PluginsMultiLanguageE21Test {

    @Test
    fun `PluginRegistry expõe metadados isCuratedItalianOnly e isExperimental sem hardcode na UI`() {
        val catalog = PluginRegistry.DEFAULT_CATALOG.associateBy { it.id }

        // Módulos de acervo curado italiano (E27 graduou PLUGIN_LYRIC_SYNC para suporte multi-idioma v2.0.0)
        assertTrue(catalog[PluginRegistry.PLUGIN_STORIE_STUDIO]!!.isCuratedItalianOnly)
        assertTrue(catalog[PluginRegistry.PLUGIN_ITALIAN_READER]!!.isCuratedItalianOnly)
        assertFalse(catalog[PluginRegistry.PLUGIN_LYRIC_SYNC]!!.isCuratedItalianOnly)
        assertTrue(catalog[PluginRegistry.PLUGIN_SHADOWING_LAB]!!.isCuratedItalianOnly)
        assertTrue(catalog[PluginRegistry.PLUGIN_IMITAZIONE]!!.isCuratedItalianOnly)

        // Geradores multi-idioma não são restritos ao acervo IT
        assertFalse(catalog[PluginRegistry.PLUGIN_GRADED_STORY]!!.isCuratedItalianOnly)
        assertFalse(catalog[PluginRegistry.PLUGIN_SOCRATIC_CAGE]!!.isCuratedItalianOnly)
        assertFalse(catalog[PluginRegistry.PLUGIN_DIALOGHI]!!.isCuratedItalianOnly)

        // E25/E26/E27 graduaram Anki/Notion, Obsidian e Lyric Sync para estáveis (apenas Google Docs permanece experimental)
        assertFalse(catalog[PluginRegistry.PLUGIN_ANKI_NOTION]!!.isExperimental)
        assertFalse(catalog[PluginRegistry.PLUGIN_OBSIDIAN_VAULT]!!.isExperimental)
        assertFalse(catalog[PluginRegistry.PLUGIN_LYRIC_SYNC]!!.isExperimental)
        assertFalse(catalog[PluginRegistry.PLUGIN_FLASHCARDS]!!.isExperimental)
        assertTrue(catalog[PluginRegistry.PLUGIN_GOOGLE_DOCS]!!.isExperimental)
    }

    @Test
    fun `buildScenariosFromLemmas adapta idioma e bandeira ao activeTargetLanguage`() {
        val sampleLemmas = listOf(
            LemmaItem(id = "1", lemma = "window", pos = "NOUN", translation = "janela", textShare = 1.0, globalUtility = 50, priorityScore = 10.0, tier = Tier.ESSENTIAL, retentionState = 0, variations = emptyList(), exampleSentence = "Open the window."),
            LemmaItem(id = "2", lemma = "journey", pos = "NOUN", translation = "viagem", textShare = 1.0, globalUtility = 50, priorityScore = 9.0, tier = Tier.ESSENTIAL, retentionState = 0, variations = emptyList(), exampleSentence = "Long journey."),
            LemmaItem(id = "3", lemma = "river", pos = "NOUN", translation = "rio", textShare = 1.0, globalUtility = 50, priorityScore = 8.0, tier = Tier.ESSENTIAL, retentionState = 0, variations = emptyList(), exampleSentence = "Deep river.")
        )
        val enPreset = LanguagePresetRegistry.forCode("en")
        val scenariosEn = buildScenariosFromLemmas(sampleLemmas, enPreset)

        assertEquals(1, scenariosEn.size)
        val scenario = scenariosEn.first()
        assertTrue(scenario.title.contains("Inglês"))
        assertEquals(enPreset.flagEmoji, scenario.turni.first().speakerAvatar)
        assertTrue(scenario.turni.first().fraseIt.contains("Hello!", ignoreCase = true))
        assertTrue(scenario.turni.first().fraseIt.contains("window"))
    }
}
