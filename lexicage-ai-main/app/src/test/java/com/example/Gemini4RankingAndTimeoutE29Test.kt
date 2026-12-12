package com.example

import com.example.data.llm.GeminiLlmBackend
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Gemini4RankingAndTimeoutE29Test {

    @Test
    fun rankGeminiChatModels_prioritizesHydrogenOverNeonArgonAndCarbon() {
        val ranked = LLMManager.rankGeminiChatModels(
            listOf(
                "gemini-4-carbon",
                "gemini-4-argon",
                "gemini-4-neon",
                "gemini-4-hydrogen",
                "gemini-2.5-flash"
            )
        )
        assertEquals("gemini-4-hydrogen", ranked[0])
        assertEquals("gemini-4-neon", ranked[1])
        assertEquals("gemini-4-argon", ranked[2])
        assertEquals("gemini-4-carbon", ranked[3])
        assertEquals("gemini-2.5-flash", ranked[4])
    }

    @Test
    fun geminiBackend_fallsBackToFastModelWhenPrimaryExceedsPerAttemptTimeout() = runBlocking {
        val tried = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                tried.add(url)
                if (url.contains("gemini-4-argon")) {
                    // Simula modelo pesado travado / alta demanda
                    Thread.sleep(800L)
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"candidates":[{"content":{"parts":[{"text":"Ciao! Come stai?"}]}}]}""".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val backend = GeminiLlmBackend(
            client = client,
            keyResolver = { it.geminiApiKey },
            maxNon404Attempts = 4,
            perAttemptTimeoutMs = 300L,
            delayFn = {}
        )
        val cfg = LLMConfig(
            provider = LLMProvider.GEMINI,
            geminiApiKey = "AIzaTestKey123",
            geminiSelectedModel = "gemini-4-argon"
        )

        val res = backend.complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertTrue("Deve concluir com sucesso no fallback rápido após timeout do modelo pesado", res is LlmResult.Ok)
        assertEquals("Ciao! Come stai?", (res as LlmResult.Ok).text)
        assertTrue("Primeiro deve tentar gemini-4-argon", tried.first().contains("gemini-4-argon"))
        assertTrue("Deve cair para modelo rápido (gemini-2.5-flash)", tried.any { it.contains("gemini-2.5-flash") })
    }
}
