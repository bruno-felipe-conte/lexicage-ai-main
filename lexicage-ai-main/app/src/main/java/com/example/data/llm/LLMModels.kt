package com.example.data.llm

import androidx.compose.runtime.Immutable
import com.example.model.BonusWord

enum class LLMProvider {
    GEMINI,
    OLLAMA,
    CUSTOM_API,
    NATIVE
}

/**
 * Fonte única dos identificadores de modelo padrão (ADR 0058).
 * Qualquer default de modelo Gemini deve referenciar estas constantes em vez de literais.
 */
object LlmModelDefaults {
    /** Modelo Gemini padrão da conversa (Fase 1). */
    const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"

    /** Modelo Gemini leve padrão para a análise pedagógica (Fase 2). */
    const val DEFAULT_GEMINI_ANALYSIS_MODEL = "gemini-2.5-flash-lite"

    /** Orçamento mínimo de saída em nuvem nas Fases 1 e 2 (AGENTS.md: compatibilidade com modelos thinking). */
    const val CLOUD_MIN_MAX_TOKENS = 2048
}

@Immutable
data class LLMConfig(
    val provider: LLMProvider = LLMProvider.GEMINI,
    val geminiApiKey: String = "",
    val geminiSelectedModel: String = LlmModelDefaults.DEFAULT_GEMINI_MODEL,
    val allowCloudFallbackInNative: Boolean = false,
    val ollamaEnabled: Boolean = false,
    // S4: sem URL padrão. `10.0.2.2` é o host do emulador; num aparelho real em LAN 10.0.2.0/24
    // o default enviaria prompts em texto claro para um host arbitrário. O usuário escolhe em Ajustes.
    val ollamaBaseUrl: String = "",
    val ollamaModel: String = "llama3:latest",
    val customBaseUrl: String = "https://api.groq.com/openai/v1",
    val customApiKey: String = "",
    val customPrimaryModel: String = "llama-3.3-70b-versatile",
    val customFallbackModels: List<String> = listOf("llama-3.1-8b-instant"),
    val twoPhaseStreamingEnabled: Boolean = true,
    /**
     * Modelo usado na Fase 2 (análise pedagógica). Aplica-se somente ao provedor Gemini;
     * nos demais provedores a Fase 2 mantém o modelo principal (ADR 0058).
     */
    val analysisModel: String = LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL,
    /** Fase 2 on-device é opt-in: desligada por padrão para liberar o motor local (ADR 0058). */
    val onDevicePhase2Enabled: Boolean = false,
    /** C9 parte 2: regeneração automática silenciosa (1 tentativa) on-device se sair fora do idioma-alvo. */
    val nativeLanguageRegenEnabled: Boolean = true
) {
    /**
     * Modelo Gemini a usar na Fase 2, ou `null` quando a Fase 2 deve manter o modelo principal
     * (provedores não-Gemini ou campo em branco).
     */
    fun resolvedGeminiAnalysisModel(): String? {
        if (provider != LLMProvider.GEMINI) return null
        return analysisModel.trim().takeIf { it.isNotBlank() }
    }
}

data class LLMResponse(
    val text: String,
    val bonusWords: List<BonusWord>,
    val providerUsed: LLMProvider,
    val modelUsed: String,
    val fallbackTriggered: Boolean = false,
    val fallbackReason: String? = null
)
