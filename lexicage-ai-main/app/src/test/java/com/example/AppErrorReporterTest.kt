package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.data.AppLanguage
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.data.diagnostics.SensitiveDataRedactor
import com.example.model.ChatMessage
import com.example.model.ChatTurnError
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.components.DiagnosticsCenterSection
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AppErrorReporterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        val dir = tempFolder.newFolder("diagnostics_test")
        AppErrorReporter.initWithDirectory(dir, installUncaughtHandler = false)
        AppErrorReporter.clearAll()
    }

    @Test
    fun redactor_masksGeminiOpenAiGroqAndBearerSecrets() {
        val dirtyText = """
            Falha HTTP 401 com url https://generativelanguage.googleapis.com?key=AIzaSyD91234567890abcdefGHIJK
            Header Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9
            OpenAI sk-proj-1234567890abcdefghijklmnop e Groq gsk_9876543210abcdefghijklmno
        """.trimIndent()

        val clean = SensitiveDataRedactor.redact(dirtyText)
        assertFalse(clean.contains("AIzaSyD91234567890abcdefGHIJK"))
        assertFalse(clean.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
        assertFalse(clean.contains("sk-proj-1234567890abcdefghijklmnop"))
        assertFalse(clean.contains("gsk_9876543210abcdefghijklmno"))
        assertTrue(clean.contains("[REDACTED]"))
    }

    @Test
    fun runCatchingReported_rethrowsCancellationExceptionWithoutRecordingError() {
        var cancellationRethrown = false
        try {
            AppErrorReporter.runCatchingReported(
                domain = ErrorDomain.LLM_CLOUD,
                code = "ERR-LLM-CANCEL",
                operation = "generateTutorTurn"
            ) {
                throw CancellationException("Coroutine cancelada pelo usuário")
            }
        } catch (_: CancellationException) {
            cancellationRethrown = true
        }

        assertTrue("CancellationException deve ser relançada", cancellationRethrown)
        assertTrue("Cancelamento não deve poluir lista de erros", AppErrorReporter.events.value.isEmpty())
    }

    @Test
    fun report_extractsRootCauseSanitizesSecretsDeduplicatesAndBuildsReport() {
        val root = IOException("Connection reset com token sk-1234567890abcdef1234")
        val wrapper = IllegalStateException("Falha ao consultar provedor customizado", root)

        val ev1 = AppErrorReporter.report(
            domain = ErrorDomain.LLM_CLOUD,
            code = "ERR-LLM-HTTP-IO",
            operation = "OpenAiCompatLlmBackend.execute",
            throwable = wrapper,
            userMessage = "Não foi possível conectar ao provedor.",
            metadata = mapOf("provider" to "OPENAI", "apiKey" to "sk-1234567890abcdef1234"),
            nowMs = 10_000L
        )
        assertNotNull(ev1)
        assertEquals("IllegalStateException", ev1!!.exceptionClass)
        assertTrue(ev1.rootCauseMessage.contains("Connection reset"))
        assertFalse(ev1.rootCauseMessage.contains("sk-1234567890abcdef1234"))
        assertEquals("[REDACTED]", ev1.metadata["apiKey"])

        // Mesmo erro 500ms depois -> deduplicado
        AppErrorReporter.report(
            domain = ErrorDomain.LLM_CLOUD,
            code = "ERR-LLM-HTTP-IO",
            operation = "OpenAiCompatLlmBackend.execute",
            throwable = wrapper,
            userMessage = "Não foi possível conectar ao provedor.",
            nowMs = 10_500L
        )
        assertEquals(1, AppErrorReporter.events.value.size)

        val reportText = AppErrorReporter.buildDiagnosticReport(mapOf("Backend Ativo" to "GEMINI"))
        assertTrue(reportText.contains("ERR-LLM-HTTP-IO"))
        assertTrue(reportText.contains("OpenAiCompatLlmBackend.execute"))
        assertFalse(reportText.contains("sk-1234567890abcdef1234"))
    }

    @Test
    fun fatalCrash_isPersistedAndReloadedInNextSession() {
        val dir = tempFolder.newFolder("crash_recovery_test")
        AppErrorReporter.initWithDirectory(dir, installUncaughtHandler = false)
        AppErrorReporter.clearAll()

        AppErrorReporter.recordFatalCrashSynchronously(
            threadName = "main",
            throwable = OutOfMemoryError("Falha ao alocar tensor GGUF 4GB")
        )
        assertNotNull(AppErrorReporter.lastFatalCrash.value)

        // Simula novo boot do app lendo o mesmo diretório
        AppErrorReporter.initWithDirectory(dir, installUncaughtHandler = false)
        val recovered = AppErrorReporter.lastFatalCrash.value
        assertNotNull("Crash da sessão anterior deve ser recuperado no boot", recovered)
        assertEquals("ERR-CRASH-UNCAUGHT", recovered!!.code)
        assertEquals(ErrorSeverity.FATAL, recovered.severity)
        assertTrue(recovered.technicalMessage.contains("Falha ao alocar tensor GGUF"))

        AppErrorReporter.dismissLastFatalCrash()
        assertNull(AppErrorReporter.lastFatalCrash.value)
    }

    @Test
    fun diagnosticsCenterSection_displaysEventsOpensModalAndClearsLogs() {
        val recorded = AppErrorReporter.report(
            domain = ErrorDomain.SPEECH_AUDIO,
            code = "ERR-SPEECH-STT-PERMISSION",
            operation = "SpeechManager.RecognitionListener.onError",
            throwable = SecurityException("RECORD_AUDIO permission missing"),
            userMessage = "Permissão de microfone negada."
        )!!

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                DiagnosticsCenterSection(theme = ThemeConfig.Default)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("diagnostics_center_section").assertIsDisplayed()
        val itemNode = composeRule.onNodeWithTag("diagnostic_event_item_${recorded.id}")
        itemNode.assertIsDisplayed()
        val itemHeight = itemNode.getUnclippedBoundsInRoot().height
        assertTrue("Event item height was $itemHeight (< 48.dp)", itemHeight >= 47.9.dp)

        // Toca no item -> abre ErrorDetailModal com causa e stacktrace
        itemNode.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("error_detail_modal").assertExists()

        // Fecha o modal
        composeRule.onNodeWithTag("error_modal_close_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("error_detail_modal").fetchSemanticsNodes().isEmpty())

        // Limpa registros -> exibe empty state
        composeRule.onNodeWithTag("diagnostics_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_empty_state").assertIsDisplayed()
    }

    @Test
    fun conversaScreen_errorCardInspectButton_opensErrorDetailModal() {
        val recorded = AppErrorReporter.report(
            domain = ErrorDomain.LLM_CLOUD,
            code = "ERR-LLM-AUTH-401",
            operation = "GeminiLlmBackend.complete",
            throwable = IllegalStateException("HTTP 401 API key invalid"),
            userMessage = "Chave de API inválida no Gemini."
        )!!

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(ChatMessage(id = "u1", sender = MessageSender.USER, text = "Ciao!")),
                    isListening = false,
                    isHandsFree = false,
                    isGenerating = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    chatTurnError = ChatTurnError(
                        lastUserText = "Ciao!",
                        message = "Chave de API inválida no Gemini.",
                        diagnosticCode = recorded.code,
                        diagnosticEventId = recorded.id
                    ),
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()

        val inspectBtn = composeRule.onNodeWithTag("chat_turn_inspect_error_button")
        inspectBtn.assertIsDisplayed()
        val h = inspectBtn.getUnclippedBoundsInRoot().height
        assertTrue("Inspect error button height was $h (< 48.dp)", h >= 47.9.dp)

        inspectBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("error_detail_modal").assertExists()
    }
}
