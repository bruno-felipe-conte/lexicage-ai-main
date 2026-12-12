package com.example.chat

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.llm.ContextPack
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmError
import com.example.data.llm.LlmTurnException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NativeLlmIntegrationTest {

    @Test
    fun testNativeTutorTurnWithoutActiveModelReturnsGuidanceMessage() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = LLMManager(app)

        val contextPack = ContextPack(
            systemInstruction = "You are LexiCage AI",
            candidateLemmasToJudge = listOf("parlare"),
            recentHistory = emptyList(),
            rollingSummary = "Nessun riassunto precedente"
        )

        try {
            manager.generateTutorTurn(
                userMessage = "Ciao!",
                contextPack = contextPack,
                config = LLMConfig(provider = LLMProvider.NATIVE)
            )
            fail("Sem modelo offline ativo, generateTutorTurn deve lançar LlmTurnException em vez de salvar resposta falsa")
        } catch (e: LlmTurnException) {
            assertEquals(LlmError.NotConfigured, e.llmError)
            assertTrue(e.requiresConfiguration)
            assertTrue(
                "Deve orientar o usuário a abrir Ajustes para configurar modelo (.litertlm): ${e.message}",
                e.message.contains("Ajustes") && e.message.contains(".litertlm")
            )
        }
    }

    @Test
    fun testNativeGenerateWithoutActiveModelFallsBackToRules() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = LLMManager(app)

        val response = manager.generate(
            userMessage = "Ciao!",
            history = emptyList(),
            allowedLemmas = emptyList(),
            config = LLMConfig(provider = LLMProvider.NATIVE)
        )

        assertNotNull(response)
        assertEquals(LLMProvider.NATIVE, response.providerUsed)
        assertTrue(response.text.isNotBlank())
    }
}
