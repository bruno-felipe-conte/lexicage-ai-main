package com.example.ui.screens

import androidx.compose.runtime.Immutable
import com.example.data.AppLanguage
import com.example.data.PluginDescriptor
import com.example.data.PluginRegistry

@Immutable
enum class StudyIntent {
    READ_CAPTURE,
    MEMORIZE,
    SPEAK_LISTEN,
    DIALOGUE_VOCAB,
    CONNECTORS
}

@Immutable
data class StudyIntentSection(
    val intent: StudyIntent,
    val title: String,
    val subtitle: String,
    val plugins: List<PluginDescriptor>
)

/**
 * Classificador determinístico dos 12 plugins por intenção de estudo (ADR 0016 / Onda UX-2).
 * Organiza a descoberta sem remover nenhuma funcionalidade existente.
 */
object StudyIntentGrouping {

    fun intentFor(pluginId: String): StudyIntent = when (pluginId) {
        PluginRegistry.PLUGIN_STORIE_STUDIO,
        PluginRegistry.PLUGIN_GRADED_STORY,
        PluginRegistry.PLUGIN_ITALIAN_READER -> StudyIntent.READ_CAPTURE

        PluginRegistry.PLUGIN_FLASHCARDS -> StudyIntent.MEMORIZE

        PluginRegistry.PLUGIN_IMITAZIONE,
        PluginRegistry.PLUGIN_SHADOWING_LAB,
        PluginRegistry.PLUGIN_LYRIC_SYNC -> StudyIntent.SPEAK_LISTEN

        PluginRegistry.PLUGIN_DIALOGHI,
        PluginRegistry.PLUGIN_SOCRATIC_CAGE,
        PluginRegistry.PLUGIN_VOCABOLARIO -> StudyIntent.DIALOGUE_VOCAB

        PluginRegistry.PLUGIN_ANKI_NOTION,
        PluginRegistry.PLUGIN_OBSIDIAN_VAULT,
        PluginRegistry.PLUGIN_GOOGLE_DOCS -> StudyIntent.CONNECTORS

        else -> StudyIntent.DIALOGUE_VOCAB
    }

    fun groupByIntent(
        plugins: List<PluginDescriptor>,
        @Suppress("UNUSED_PARAMETER") language: AppLanguage
    ): List<StudyIntentSection> {
        if (plugins.isEmpty()) return emptyList()
        val byIntent = plugins.groupBy { intentFor(it.id) }

        return StudyIntent.entries.mapNotNull { intent ->
            val items = byIntent[intent].orEmpty()
            if (items.isEmpty()) return@mapNotNull null
            val (title, subtitle) = when (intent) {
                StudyIntent.READ_CAPTURE -> "Ler & Capturar" to "Textos bilíngues, notícias e histórias graduadas"
                StudyIntent.MEMORIZE -> "Memorizar (SRS)" to "Flashcards adaptativos e consolidação diária"
                StudyIntent.SPEAK_LISTEN -> "Falar & Ouvir" to "Pronúncia, shadowing prosódico e músicas"
                StudyIntent.DIALOGUE_VOCAB -> "Dialogar & Vocabulário" to "Cenários situacionais, maiêutica e explorador"
                StudyIntent.CONNECTORS -> "Conectores Externos" to "Sincronização com Anki, Notion, Obsidian e Google Docs"
            }
            StudyIntentSection(
                intent = intent,
                title = title,
                subtitle = subtitle,
                plugins = items
            )
        }
    }
}
