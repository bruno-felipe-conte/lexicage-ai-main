package com.example

import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.OpenAiCompatLlmBackend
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
class OpenCodeAndOpenRouterE31Test {

    @Test
    fun resolveModelsEndpoint_supportsOpenCodeAndOpenRouterOfficialRoutes() {
        assertEquals(
            "https://opencode.ai/inference/v1/models",
            OpenAiCompatLlmBackend.resolveModelsEndpoint(OpenAiCompatLlmBackend.OPENCODE_BASE_URL)
        )
        assertEquals(
            "https://openrouter.ai/api/v1/models",
            OpenAiCompatLlmBackend.resolveModelsEndpoint(OpenAiCompatLlmBackend.OPENROUTER_BASE_URL)
        )
        assertEquals("OpenCode", OpenAiCompatLlmBackend.resolveProviderDisplayName(OpenAiCompatLlmBackend.OPENCODE_BASE_URL))
        assertEquals("OpenRouter", OpenAiCompatLlmBackend.resolveProviderDisplayName(OpenAiCompatLlmBackend.OPENROUTER_BASE_URL))
    }

    @Test
    fun openRouterRequest_attachesOfficialRefererAndTitleHeaders() = runBlocking {
        var capturedReferer: String? = null
        var capturedTitle: String? = null
        var capturedAuth: String? = null
        var capturedUrl: String? = null

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedUrl = req.url.toString()
                capturedAuth = req.header("Authorization")
                capturedReferer = req.header("HTTP-Referer")
                capturedTitle = req.header("X-Title")
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """{"choices":[{"message":{"content":"Ciao da OpenRouter!"}}]}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                    .build()
            })
            .build()

        val backend = OpenAiCompatLlmBackend(client)
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL,
            customApiKey = "sk-or-test-key",
            customPrimaryModel = "openrouter/auto"
        )

        val res = backend.complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertTrue(res is LlmResult.Ok)
        assertEquals("https://openrouter.ai/api/v1/chat/completions", capturedUrl)
        assertEquals("Bearer sk-or-test-key", capturedAuth)
        assertEquals("https://lexicage.app", capturedReferer)
        assertEquals("LexiCage AI", capturedTitle)
    }

    @Test
    fun openCodeInference_fetchesModelsFromOfficialV1ModelsEndpoint() = runBlocking {
        var capturedUrl: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedUrl = req.url.toString()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """{"data":[{"id":"gpt-4o-mini"},{"id":"claude-sonnet-4-5"}]}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                    .build()
            })
            .build()

        val res = OpenAiCompatLlmBackend.fetchAvailableModels(
            client = client,
            baseUrl = OpenAiCompatLlmBackend.OPENCODE_BASE_URL,
            apiKey = "oc_test_key"
        )
        assertTrue(res.isSuccess)
        assertEquals("https://opencode.ai/inference/v1/models", capturedUrl)
        assertEquals(listOf("claude-sonnet-4-5", "gpt-4o-mini"), res.getOrNull())
    }

    @Test
    fun fetchAvailableModels_filtersNonChatCompletionsAndBatchModels() = runBlocking {
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """
                        {
                          "data": [
                            {"id":"big-pickle","api":{"chat-completions":{"base_url":"https://opencode.ai/inference/openai/v1"}}},
                            {"id":"claude-fable-5","api":{"messages":{"base_url":"https://opencode.ai/inference/anthropic/v1"}}},
                            {"id":"jev-1.13","api":{"systemone":{"base_url":"https://opencode.ai/inference/systemone/v1"}}},
                            {"id":"google/gemini-2.5-flash:batch"},
                            {"id":"google/gemini-2.5-flash"}
                          ]
                        }
                        """.trimIndent().toResponseBody("application/json".toMediaType())
                    )
                    .build()
            })
            .build()

        val res = OpenAiCompatLlmBackend.fetchAvailableModels(
            client = client,
            baseUrl = OpenAiCompatLlmBackend.OPENCODE_BASE_URL,
            apiKey = "oc_test_key"
        )
        assertTrue(res.isSuccess)
        assertEquals(listOf("big-pickle", "google/gemini-2.5-flash"), res.getOrNull())
    }

    @Test
    fun openAiCompatBackend_treatsJsonNullContentAsParseFailureAndKeepsHttpDetail() = runBlocking {
        val nullContentClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"choices":[{"message":{"content":null}}]}""".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL,
            customApiKey = "sk-or-test-key",
            customPrimaryModel = "openrouter/free"
        )

        val nullRes = OpenAiCompatLlmBackend(nullContentClient)
            .complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertTrue(nullRes is LlmResult.Fail)
        assertTrue((nullRes as LlmResult.Fail).error is com.example.data.llm.LlmError.Parse)

        val err402Client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(402)
                    .message("Payment Required")
                    .body("""{"error":{"message":"Insufficient balance"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val errRes = OpenAiCompatLlmBackend(err402Client)
            .complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertTrue(errRes is LlmResult.Fail)
        val err = (errRes as LlmResult.Fail).error as com.example.data.llm.LlmError.Http
        assertEquals(402, err.code)
        assertEquals("Insufficient balance", err.detail)
    }

    @Test
    fun huggingFaceRouter_resolvesOfficialRoutesAndExecutesChatCompletion() = runBlocking {
        assertEquals(
            "https://router.huggingface.co/v1/models",
            OpenAiCompatLlmBackend.resolveModelsEndpoint(OpenAiCompatLlmBackend.HUGGINGFACE_BASE_URL)
        )
        assertEquals(
            "Hugging Face",
            OpenAiCompatLlmBackend.resolveProviderDisplayName(OpenAiCompatLlmBackend.HUGGINGFACE_BASE_URL)
        )

        var capturedUrl: String? = null
        var capturedAuth: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedUrl = req.url.toString()
                capturedAuth = req.header("Authorization")
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """{"choices":[{"message":{"content":"Ciao da Hugging Face!"}}]}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                    .build()
            })
            .build()

        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.HUGGINGFACE_BASE_URL,
            customApiKey = "hf_test_token_123",
            customPrimaryModel = "Qwen/Qwen2.5-7B-Instruct"
        )
        val res = OpenAiCompatLlmBackend(client)
            .complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)

        assertTrue(res is LlmResult.Ok)
        val ok = res as LlmResult.Ok
        assertEquals("https://router.huggingface.co/v1/chat/completions", capturedUrl)
        assertEquals("Bearer hf_test_token_123", capturedAuth)
        assertEquals("Hugging Face (Qwen/Qwen2.5-7B-Instruct)", ok.label)
        assertEquals("Ciao da Hugging Face!", ok.text)
    }

    @Test
    fun openAiCompatBackend_fallsBackToSecondaryModelOn400ModelUnavailable() = runBlocking {
        val triedModels = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val bodyText = okio.Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
                val reqModel = org.json.JSONObject(bodyText).optString("model")
                triedModels.add(reqModel)
                if (reqModel == "big-pickle") {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(400)
                        .message("Bad Request")
                        .body("""{"error":{"message":"Upstream request failed: Model is unavailable."}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val isStream = bodyText.contains("\"stream\":true")
                    val payload = if (isStream) {
                        "data: {\"choices\":[{\"delta\":{\"content\":\"Ciao fallback!\"}}]}\n\ndata: [DONE]\n\n"
                    } else {
                        """{"choices":[{"message":{"content":"Ciao fallback!"}}]}"""
                    }
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(payload.toResponseBody((if (isStream) "text/event-stream" else "application/json").toMediaType()))
                        .build()
                }
            })
            .build()

        val backend = OpenAiCompatLlmBackend(client)
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.OPENCODE_BASE_URL,
            customApiKey = "oc_test_key",
            customPrimaryModel = "big-pickle",
            customFallbackModels = listOf("openrouter/free")
        )
        val req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao"))

        val completeRes = backend.complete(req, cfg) as LlmResult.Ok
        assertEquals("Ciao fallback!", completeRes.text)
        assertEquals(listOf("big-pickle", "openrouter/free"), triedModels)

        triedModels.clear()
        val streamedChunks = StringBuilder()
        val streamRes = backend.stream(req, cfg) { streamedChunks.append(it) } as LlmResult.Ok
        assertEquals("Ciao fallback!", streamRes.text)
        assertEquals("Ciao fallback!", streamedChunks.toString())
        assertEquals(listOf("big-pickle", "openrouter/free"), triedModels)
    }

    @Test
    fun openAiCompatBackend_skipsLegacyGroqDefaultFallbackWhenCallingOpenRouter() = runBlocking {
        val triedModels = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val bodyText = okio.Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
                triedModels.add(org.json.JSONObject(bodyText).optString("model"))
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Unavailable")
                    .body("""{"error":{"message":"Temporary error"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL,
            customApiKey = "sk-or-test-key",
            customPrimaryModel = "openrouter/free"
            // customFallbackModels mantém o padrão legado listOf("llama-3.1-8b-instant")
        )
        OpenAiCompatLlmBackend(client).complete(LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")), cfg)
        assertEquals(listOf("openrouter/free"), triedModels)
    }
}
