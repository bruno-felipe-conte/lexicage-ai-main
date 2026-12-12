package com.example.data.llm

import androidx.compose.runtime.Immutable
import com.example.model.BonusWord

enum class LLMProvider {
    GEMINI,
    OLLAMA,
    CUSTOM_API,
    NATIVE
}

@Immutable
data class LLMConfig(
    val provider: LLMProvider = LLMProvider.GEMINI,
    val geminiApiKey: String = "",
    val geminiSelectedModel: String = "gemini-2.5-flash",
    val allowCloudFallbackInNative: Boolean = false,
    val ollamaEnabled: Boolean = false,
    val ollamaBaseUrl: String = "http://10.0.2.2:11434",
    val ollamaModel: String = "llama3:latest",
    val customBaseUrl: String = "https://api.groq.com/openai/v1",
    val customApiKey: String = "",
    val customPrimaryModel: String = "llama-3.3-70b-versatile",
    val customFallbackModels: List<String> = listOf("llama-3.1-8b-instant"),
    val twoPhaseStreamingEnabled: Boolean = true
)

data class LLMResponse(
    val text: String,
    val bonusWords: List<BonusWord>,
    val providerUsed: LLMProvider,
    val modelUsed: String,
    val fallbackTriggered: Boolean = false,
    val fallbackReason: String? = null
)
