package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.diagnostics.AppMetricsTracker
import com.example.data.diagnostics.MetricCategory
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.model.ChatMessage
import com.example.model.ConversationWordStats
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.computeUserWordFrequencies
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Testes da Etapa 30 (E30 / v2.1.0):
 * - Contagem de palavras únicas e frequência no formato "3x ciao" na Conversa.
 * - Telemetria local de desempenho (AppMetricsTracker) com redação de segredos e relatório unificado.
 * - Timeout dedicado de 120s para LLMProvider.NATIVE vs 45s para nuvem.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UxPolishAndMetricsE30Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun computeUserWordFrequencies_countsRepeatedWordsAsSingleEntryWithFrequency() {
        val messages = listOf(
            ChatMessage(sender = MessageSender.AI, text = "Ciao! Benvenuto!"),
            ChatMessage(sender = MessageSender.USER, text = "Ciao! Ciao amico, grazie!"),
            ChatMessage(sender = MessageSender.USER, text = "ciao ancora")
        )

        val freqs = computeUserWordFrequencies(messages)
        // Palavras únicas do usuário: ciao(3), amico(1), ancora(1), grazie(1)
        assertEquals(4, freqs.size)
        assertEquals("ciao" to 3, freqs.first())
        assertTrue(freqs.any { it == ("grazie" to 1) })
        // Palavras apenas da IA ("benvenuto") não devem entrar na contagem do aluno
        assertFalse(freqs.any { it.first == "benvenuto" })
    }

    @Test
    fun conversaScreen_displaysGroupedWordFrequencyChipsAs3xCiao() {
        val messages = listOf(
            ChatMessage(sender = MessageSender.USER, text = "Ciao! Ciao! Ciao grazie")
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = messages,
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    conversationWordStats = ConversationWordStats(userWords = 4, aiWords = 0, totalWords = 4)
                )
            }
        }

        // Expande o breakdown da pílula contadora
        composeRule.onNodeWithTag("chat_word_count_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_word_freq_chip_ciao").assertIsDisplayed()
        composeRule.onNodeWithText("3x ciao").assertIsDisplayed()
        composeRule.onNodeWithText("1x grazie").assertIsDisplayed()
    }

    @Test
    fun appMetricsTracker_recordsLatencyTtftTokPerSecAndBuildsRedactedReport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppMetricsTracker.init(context)
        AppMetricsTracker.clearAll()

        AppMetricsTracker.record(
            category = MetricCategory.LLM_NATIVE,
            operation = "gguf.stream",
            durationMs = 4_200L,
            success = true,
            ttftMs = 650L,
            tokensPerSec = 14.8,
            provider = "NATIVE_GGUF",
            model = "qwen3-1.7b",
            detail = "token=AIzaSecretKeyShouldBeRedacted123456"
        )
        AppMetricsTracker.record(
            category = MetricCategory.LLM_CLOUD,
            operation = "FallbackChain.runStream",
            durationMs = 1_800L,
            success = true,
            ttftMs = 350L,
            provider = "gemini",
            model = "Gemini (gemini-4-hydrogen)"
        )

        val summary = AppMetricsTracker.summarySnapshot()
        assertEquals(2, summary.totalSamples)
        assertEquals(2, summary.llmSamples)
        assertEquals(3_000L, summary.avgLlmLatencyMs)
        assertEquals(4_200L, summary.maxLlmLatencyMs)
        assertEquals(500L, summary.avgTtftMs)
        assertEquals(100, summary.successRatePercent)

        val report = AppMetricsTracker.buildMetricsReportSection()
        assertTrue(report.contains("MÉTRICAS DE DESEMPENHO"))
        assertTrue(report.contains("14.8 tok/s"))
        assertTrue(report.contains("ttft=650ms"))
        assertFalse("Segredo em detail deve ser mascarado", report.contains("AIzaSecretKeyShouldBeRedacted"))

        AppMetricsTracker.clearAll()
    }

    @Test
    fun llmManager_usesDedicated120sTimeoutForNativeProvider() {
        assertEquals(120_000L, LLMManager.tutorTimeoutFor(LLMProvider.NATIVE))
        assertEquals(45_000L, LLMManager.tutorTimeoutFor(LLMProvider.GEMINI))
    }
}
