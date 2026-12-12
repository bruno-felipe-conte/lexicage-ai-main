package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.data.PluginRegistry
import com.example.data.intent.ChatIntentDetector
import com.example.data.local.LexiCageDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase6PL4bChatIntentTest {

    @Test
    fun detector_twelvePositivePhrasesMapToRightPlugins() {
        val cases = listOf(
            "me faz flashcards disso" to PluginRegistry.PLUGIN_FLASHCARDS,
            "flashcards disso" to PluginRegistry.PLUGIN_FLASHCARDS,
            "crie uma revisão espaçada com as palavras novas" to PluginRegistry.PLUGIN_FLASHCARDS,
            "quero um roleplay no restaurante" to PluginRegistry.PLUGIN_SOCRATIC_CAGE,
            "simulação na cafeteria por favor" to PluginRegistry.PLUGIN_SOCRATIC_CAGE,
            "cria uma história com essas palavras" to PluginRegistry.PLUGIN_GRADED_STORY,
            "gera um microconto sobre viagem" to PluginRegistry.PLUGIN_GRADED_STORY,
            "abre os diálogos contextuais" to PluginRegistry.PLUGIN_DIALOGHI,
            "quero explorar o vocabulário" to PluginRegistry.PLUGIN_VOCABOLARIO,
            "vamos treinar pronúncia" to PluginRegistry.PLUGIN_SHADOWING_LAB,
            "abre o shadowing" to PluginRegistry.PLUGIN_SHADOWING_LAB,
            "quero praticar imitação de pronúncia" to PluginRegistry.PLUGIN_IMITAZIONE,
            "me mostra um artigo para ler" to PluginRegistry.PLUGIN_ITALIAN_READER,
            "abre o karaokê com música" to PluginRegistry.PLUGIN_LYRIC_SYNC
        )
        for ((phrase, expectedId) in cases) {
            val detected = ChatIntentDetector.detect(phrase)
            assertNotNull("esperava intenção em '$phrase'", detected)
            assertEquals("plugin incorreto para '$phrase'", expectedId, detected!!.pluginId)
            assertTrue("confiança baixa para '$phrase': ${detected.confidence}", detected.confidence >= ChatIntentDetector.MIN_CONFIDENCE)
        }
    }

    @Test
    fun detector_eightNegativePhrasesReturnNull() {
        val negatives = listOf(
            "o que significa 'cartello'?",
            "como se diz 'guarda-chuva' em italiano?",
            "Oggi sono andato al supermercato vicino a casa mia per comprare il pane fresco, la frutta e anche un buon caffè italiano per domani mattina.",
            "ontem fiz flashcards e gostei muito da experiência",
            "quero aprender mais sobre a cultura local",
            "bom dia, tudo bem com você hoje?",
            "estudei bastante essa semana passada",
            "   "
        )
        for (phrase in negatives) {
            val detected = ChatIntentDetector.detect(phrase)
            assertNull("não devia detectar intenção em '$phrase', mas veio $detected", detected)
        }
    }

    @Test
    fun detector_extractsTopicAndWordsCorrectly() {
        val rp = ChatIntentDetector.detect("quero um roleplay no restaurante")!!
        assertEquals(PluginRegistry.PLUGIN_SOCRATIC_CAGE, rp.pluginId)
        assertEquals("restaurante", rp.topic)

        val fc = ChatIntentDetector.detect("faz flashcards com as palavras 'casa', 'pane' e 'vino'")!!
        assertEquals(PluginRegistry.PLUGIN_FLASHCARDS, fc.pluginId)
        assertEquals(listOf("casa", "pane", "vino"), fc.words)
    }

    @Test
    fun baseViewModel_interceptsIntentWithoutPersistingMessageAndOpensWithPayload() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val registry = PluginRegistry.getInstance(app)
        val wasInstalled = registry.isPluginInstalled(PluginRegistry.PLUGIN_FLASHCARDS)
        val langSettings = StudyLanguageSettings.getInstance(app)
        val prevLang = langSettings.getTargetLanguageSync()
        registry.installPluginImmediate(PluginRegistry.PLUGIN_FLASHCARDS)

        try {
            runBlocking { langSettings.setTargetLanguage("it-IT") }
            val vm = com.example.ui.BaseViewModel(app)
            val beforeConvId = vm.activeConversaId.value
            val db = LexiCageDatabase.getInstance(app)
            val beforeCount = if (beforeConvId.isNotBlank()) {
                runBlocking { db.mensagemDao().countMensagensForConversa(beforeConvId) }
            } else 0

            val sent = vm.sendMessage("me faz flashcards disso") {}
            assertFalse("intenção interceptada não deve iniciar envio ao LLM", sent)
            assertNotNull(vm.pendingPluginIntent.value)
            assertEquals(PluginRegistry.PLUGIN_FLASHCARDS, vm.pendingPluginIntent.value!!.pluginId)

            val afterInterceptCount = if (beforeConvId.isNotBlank()) {
                runBlocking { db.mensagemDao().countMensagensForConversa(beforeConvId) }
            } else 0
            assertEquals("nenhuma mensagem deve ser gravada no Room ao interceptar", beforeCount, afterInterceptCount)

            vm.confirmPluginIntent()
            assertNull(vm.pendingPluginIntent.value)
            assertEquals(PluginRegistry.PLUGIN_FLASHCARDS, registry.activePluginWorkspaceId.value)
            assertEquals("me faz flashcards disso", registry.launchContext.value?.sourceIntentText)
        } finally {
            registry.closePluginWorkspace()
            if (!wasInstalled) registry.uninstallPlugin(PluginRegistry.PLUGIN_FLASHCARDS)
            runBlocking { langSettings.setTargetLanguage(prevLang) }
        }
    }
}