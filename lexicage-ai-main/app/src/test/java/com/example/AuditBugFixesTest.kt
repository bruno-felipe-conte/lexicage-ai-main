package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.diagnostics.SensitiveDataRedactor
import com.example.data.llm.LLMManager
import com.example.data.local.LexiCageDatabase
import com.example.speech.SpeechManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
class AuditBugFixesTest {

    @Test
    fun bug005_speechManagerReturnsFalseWhenMicOrRecognizerUnavailable() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = SpeechManager(context)
        try {
            val startedListen = manager.startListening { }
            val startedHandsFree = manager.setHandsFree(true) { }
            assertFalse(startedListen)
            assertFalse(startedHandsFree)
        } finally {
            manager.destroy()
        }
    }

    @Test
    fun bug008_ingestDocumentRejectsBinaryPayloads() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val repo = VocabularyRepository(context)
        val pngHeaderAndBinary = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        )
        val result = repo.ingestDocumentSuspend("foto.png", ByteArrayInputStream(pngHeaderAndBinary))
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Formato de arquivo não suportado") == true)
    }

    @Test
    fun bug010_excluirConversaInativaPreservaConversaAtiva() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        StudyLanguageSettings.getInstance(context).setTargetLanguage("it-IT")
        val db = LexiCageDatabase.getInstance(context)
        val vocabRepo = VocabularyRepository(context)
        val chatRepo = ChatRepository(context, db, LLMManager(context), vocabRepo)

        val convA = chatRepo.criarNovaConversa("Conversa A", targetLanguage = "it-IT")
        val convB = chatRepo.criarNovaConversa("Conversa B", targetLanguage = "it-IT")
        chatRepo.setActiveConversaId(convA)

        chatRepo.excluirConversa(convB)
        assertEquals(convA, chatRepo.activeConversaId.value)

        chatRepo.excluirConversa(convA)
        assertNotEquals(convA, chatRepo.activeConversaId.value)
    }

    @Test
    fun bug012_sensitiveDataRedactorMasksOpenCodeAndOAuthTokens() {
        val raw = "Error with oc_sk_1234567890abcdef and AQ.Ab8RN6KQh6oa4vDgkgBgBJyP2J0w_acA"
        val redacted = SensitiveDataRedactor.redact(raw)
        assertFalse(redacted.contains("1234567890abcdef"))
        assertFalse(redacted.contains("Ab8RN6KQh6oa4vDgkgBgBJyP2J0w_acA"))
        assertTrue(redacted.contains("oc_sk_[REDACTED]"))
        assertTrue(redacted.contains("AQ.[REDACTED]"))
    }
}
