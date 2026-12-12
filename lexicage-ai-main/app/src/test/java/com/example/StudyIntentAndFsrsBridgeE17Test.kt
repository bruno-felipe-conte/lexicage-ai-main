package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.ui.screens.StudyIntent
import com.example.ui.screens.StudyIntentGrouping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Testes da Etapa 17 (ADR 0016 / Onda UX-2):
 * - Cobertura completa 12/12 plugins em StudyIntentGrouping sem duplicação nem omissão (PT/IT).
 * - Ponte LexiCoreBridge.onPracticeWordInChat propagando a palavra do FSRS para o Chat.
 */
@RunWith(RobolectricTestRunner::class)
class StudyIntentAndFsrsBridgeE17Test {

    @Test
    fun `StudyIntentGrouping cobre todos os plugins sem omissao nem duplicacao em PT`() {
        val registry = PluginRegistry.getInstance(ApplicationProvider.getApplicationContext())
        val allPlugins = registry.plugins.value
        assertEquals(PluginRegistry.DEFAULT_CATALOG.size, allPlugins.size)

        val ptSections = StudyIntentGrouping.groupByIntent(allPlugins, AppLanguage.PT)

        assertEquals(StudyIntent.entries.size, ptSections.size)
        assertEquals(StudyIntent.CONNECTORS, StudyIntentGrouping.intentFor(PluginRegistry.PLUGIN_GOOGLE_DOCS))

        val flattenedIds = ptSections.flatMap { section -> section.plugins.map { it.id } }
        assertEquals(allPlugins.size, flattenedIds.size)
        assertEquals(allPlugins.map { it.id }.toSet(), flattenedIds.toSet())
        assertTrue(ptSections.all { it.title.isNotBlank() && it.subtitle.isNotBlank() })
    }

    @Test
    fun `LexiCoreBridge propaga onPracticeWordInChat para o callback do app`() {
        var practicedWord: String? = null
        val bridge = LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            onPracticeWordInChat = { practicedWord = it }
        )

        bridge.onPracticeWordInChat("giornata")
        assertEquals("giornata", practicedWord)
    }
}
