package com.example.chat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmSettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Testes da Etapa 13 (ADR 0012):
 * - LlmSettingsRepository como fonte única de persistência com migração de modelos descontinuados.
 * - Flags ollamaEnabled e allowCloudFallbackInNative persistidas corretamente.
 * - LLMManager stateless (não regrava SharedPreferences em chamadas de inferência) e legado via FallbackChain.
 */
@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryAndCleanupE13Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lexicage_llm_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        LLMManager.latestObservedConfig = null
        LLMManager.boundAppContext = null
    }

    @Test
    fun `LlmSettingsRepository salva e carrega flags de privacidade e Ollama`() {
        val original = LLMConfig(
            provider = LLMProvider.NATIVE,
            geminiApiKey = "AIzaTestKeyE13",
            geminiSelectedModel = "gemini-3.6-flash",
            allowCloudFallbackInNative = true,
            ollamaEnabled = true,
            ollamaBaseUrl = "http://127.0.0.1:11434",
            ollamaModel = "qwen2.5:7b",
            customBaseUrl = "https://api.groq.com/openai/v1",
            customApiKey = "gsk_test_e13",
            customPrimaryModel = "llama-3.3-70b-versatile",
            customFallbackModels = listOf("llama-3.1-8b-instant")
        )

        LlmSettingsRepository.save(context, original)
        val loaded = LlmSettingsRepository.load(context)

        assertNotNull(loaded)
        assertEquals(LLMProvider.NATIVE, loaded!!.provider)
        assertEquals("AIzaTestKeyE13", loaded.geminiApiKey)
        assertEquals("gemini-3.6-flash", loaded.geminiSelectedModel)
        assertTrue(loaded.allowCloudFallbackInNative)
        assertTrue(loaded.ollamaEnabled)
        assertEquals("http://127.0.0.1:11434", loaded.ollamaBaseUrl)
        assertEquals("qwen2.5:7b", loaded.ollamaModel)
        assertEquals("gsk_test_e13", loaded.customApiKey)
        assertEquals(listOf("llama-3.1-8b-instant"), loaded.customFallbackModels)
    }

    @Test
    fun `LlmSettingsRepository migra modelos Gemini e Groq descontinuados automaticamente`() {
        context.getSharedPreferences("lexicage_llm_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("llm_provider", "GEMINI")
            .putString("gemini_selected_model", "gemini-2.0-flash")
            .putString("custom_fallback_models", "mixtral-8x7b-32768\ngemma2-9b-it\nllama-3.1-8b-instant")
            .commit()

        val loaded = LlmSettingsRepository.load(context)

        assertNotNull(loaded)
        assertEquals(LLMProvider.GEMINI, loaded!!.provider)
        assertEquals(LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL, loaded.geminiSelectedModel)
        assertEquals(listOf("llama-3.1-8b-instant"), loaded.customFallbackModels)
        assertFalse(loaded.ollamaEnabled)
        assertFalse(loaded.allowCloudFallbackInNative)
    }

    @Test
    @Suppress("DEPRECATION")
    fun `LLMManager generate legado delega via FallbackChain sem regravar SharedPreferences`() = runBlocking {
        LLMManager.bindContext(context)
        val manager = LLMManager(context)
        val cfg = LLMConfig(
            provider = LLMProvider.NATIVE,
            geminiApiKey = "ephemeral_key_should_not_persist",
            allowCloudFallbackInNative = false
        )

        val response = manager.generate(
            userMessage = "Ciao, parliamo della casa",
            history = emptyList(),
            allowedLemmas = emptyList(),
            config = cfg
        )

        assertEquals(LLMProvider.NATIVE, response.providerUsed)
        assertTrue(response.text.isNotBlank())
        // Confirma que a chamada de inferência não gravou nada em SharedPreferences
        assertNull(LlmSettingsRepository.load(context))
    }
}
