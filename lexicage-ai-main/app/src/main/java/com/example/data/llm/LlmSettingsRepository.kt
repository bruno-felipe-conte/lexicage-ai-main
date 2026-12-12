package com.example.data.llm

import android.content.Context
import android.util.Log
import com.example.data.security.SecretCipher

/**
 * Repositório canônico para persistência segura das configurações de LLM (ADR 0012).
 * Centraliza leitura/escrita (substituindo duplicação entre BaseViewModel e LLMManager),
 * criptografa chaves BYOK via [SecretCipher] e migra modelos legados descontinuados.
 */
object LlmSettingsRepository {

    private const val PREFS_NAME = "lexicage_llm_prefs"
    private const val KEY_PROVIDER = "provider"
    private const val KEY_PROVIDER_LEGACY = "llm_provider"
    private const val KEY_GEMINI_KEY = "gemini_api_key"
    private const val KEY_GEMINI_MODEL = "gemini_selected_model"
    private const val KEY_ALLOW_CLOUD_FALLBACK = "allow_cloud_fallback_in_native"
    private const val KEY_OLLAMA_ENABLED = "ollama_enabled"
    private const val KEY_OLLAMA_URL = "ollama_base_url"
    private const val KEY_OLLAMA_MODEL = "ollama_model"
    private const val KEY_CUSTOM_URL = "custom_base_url"
    private const val KEY_CUSTOM_KEY = "custom_api_key"
    private const val KEY_CUSTOM_MODEL = "custom_primary_model"
    private const val KEY_CUSTOM_FALLBACKS = "custom_fallback_models"
    private const val KEY_TWO_PHASE_STREAMING = "two_phase_streaming_enabled"
    private const val KEY_ANALYSIS_MODEL = "analysis_model"
    private const val KEY_ON_DEVICE_PHASE2 = "on_device_phase2_enabled"
    private const val KEY_NATIVE_LANGUAGE_REGEN = "native_language_regen_enabled"

    /**
     * Preferências de runtime (último modelo que funcionou por provedor) ficam em arquivo separado
     * para nunca serem confundidas com configuração do usuário (ADR 0012 / ADR 0058).
     */
    private const val RUNTIME_PREFS_NAME = "lexicage_llm_runtime_prefs"
    private const val KEY_LAST_WORKING_PREFIX = "last_working_model::"

    /**
     * Famílias Gemini descontinuadas (1.0, 1.5 e 2.0): qualquer seleção persistida dessas famílias
     * é migrada para [LlmModelDefaults.DEFAULT_GEMINI_MODEL] no carregamento.
     */
    private val DEPRECATED_GEMINI_MODEL_PREFIXES = listOf(
        "gemini-1.0",
        "gemini-1.5",
        "gemini-2.0"
    )

    /** Alias legado sem versão (não confundir com `gemini-pro-latest`). */
    private const val DEPRECATED_GEMINI_BARE_ALIAS = "gemini-pro"

    private val DEPRECATED_GROQ_MODELS = setOf(
        "mixtral-8x7b-32768",
        "gemma2-9b-it"
    )

    internal fun isDeprecatedGeminiModel(model: String): Boolean {
        val lower = model.trim().lowercase(java.util.Locale.ROOT).removePrefix("models/")
        if (lower.isBlank()) return false
        if (lower == DEPRECATED_GEMINI_BARE_ALIAS) return true
        return DEPRECATED_GEMINI_MODEL_PREFIXES.any { prefix -> lower == prefix || lower.startsWith("$prefix-") }
    }

    /** Memoriza o último modelo que respondeu com sucesso para uma chave de provedor (ex.: `gemini::gemini-2.5-flash`). */
    fun saveLastWorkingModel(context: Context, providerKey: String, model: String) {
        val key = providerKey.trim()
        val value = model.trim()
        if (key.isBlank() || value.isBlank()) return
        runCatching {
            context.applicationContext
                .getSharedPreferences(RUNTIME_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_WORKING_PREFIX + key, value)
                .apply()
        }
    }

    fun loadLastWorkingModel(context: Context, providerKey: String): String? {
        val key = providerKey.trim()
        if (key.isBlank()) return null
        return runCatching {
            context.applicationContext
                .getSharedPreferences(RUNTIME_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_WORKING_PREFIX + key, null)
                ?.trim()
                ?.takeIf { it.isNotBlank() && !isDeprecatedGeminiModel(it) }
        }.getOrNull()
    }

    /**
     * Versão pura (testável) de [setAnalysisModel]: `null`, em branco ou modelo Gemini descontinuado
     * voltam ao padrão [LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL] (mesma regra de [load]).
     */
    internal fun withAnalysisModel(config: LLMConfig, model: String?): LLMConfig {
        val cleaned = model?.trim().orEmpty()
        val resolved = if (cleaned.isBlank() || isDeprecatedGeminiModel(cleaned)) {
            LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL
        } else {
            cleaned
        }
        return if (config.analysisModel == resolved) config else config.copy(analysisModel = resolved)
    }

    /** Versão pura (testável) de [setOnDevicePhase2Enabled]. */
    internal fun withOnDevicePhase2Enabled(config: LLMConfig, enabled: Boolean): LLMConfig =
        if (config.onDevicePhase2Enabled == enabled) config else config.copy(onDevicePhase2Enabled = enabled)

    internal fun withNativeLanguageRegenEnabled(config: LLMConfig, enabled: Boolean): LLMConfig =
        if (config.nativeLanguageRegenEnabled == enabled) config else config.copy(nativeLanguageRegenEnabled = enabled)

    /**
     * Persiste somente o modelo da Fase 2 (análise), sem depender de ViewModel (presets).
     * [base] é a configuração sobre a qual aplicar a mudança (padrão: a persistida, ou [LLMConfig] padrão).
     * Prefira `LLMManager.setAnalysisModel(model)`, que também atualiza o cache em memória do LLMManager.
     *
     * @return a configuração resultante (já persistida).
     */
    fun setAnalysisModel(context: Context, model: String?, base: LLMConfig? = null): LLMConfig {
        val current = base ?: load(context) ?: LLMConfig()
        val updated = withAnalysisModel(current, model)
        save(context, updated)
        return updated
    }

    /**
     * Persiste somente o opt-in da Fase 2 on-device, sem depender de ViewModel (presets).
     * [base] é a configuração sobre a qual aplicar a mudança (padrão: a persistida, ou [LLMConfig] padrão).
     * Prefira `LLMManager.setOnDevicePhase2Enabled(enabled)`, que também atualiza o cache em memória.
     *
     * @return a configuração resultante (já persistida).
     */
    fun setOnDevicePhase2Enabled(context: Context, enabled: Boolean, base: LLMConfig? = null): LLMConfig {
        val current = base ?: load(context) ?: LLMConfig()
        val updated = withOnDevicePhase2Enabled(current, enabled)
        save(context, updated)
        return updated
    }

    fun setNativeLanguageRegenEnabled(context: Context, enabled: Boolean, base: LLMConfig? = null): LLMConfig {
        val current = base ?: load(context) ?: LLMConfig()
        val updated = withNativeLanguageRegenEnabled(current, enabled)
        save(context, updated)
        return updated
    }

    /**
     * S7 (LGPD art. 18 VI): remove as chaves de API persistidas (Gemini e OpenAI-compat),
     * mantendo as demais preferências. Usado por "Apagar todos os dados".
     */
    fun clearSecrets(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_GEMINI_KEY)
                .remove(KEY_CUSTOM_KEY)
                .apply()
        }
    }

    fun save(context: Context, config: LLMConfig) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PROVIDER, config.provider.name)
                .putString(KEY_PROVIDER_LEGACY, config.provider.name)
                .putString(KEY_GEMINI_KEY, SecretCipher.encrypt(config.geminiApiKey))
                .putString(KEY_GEMINI_MODEL, config.geminiSelectedModel)
                .putBoolean(KEY_ALLOW_CLOUD_FALLBACK, config.allowCloudFallbackInNative)
                .putBoolean(KEY_OLLAMA_ENABLED, config.ollamaEnabled)
                .putString(KEY_OLLAMA_URL, config.ollamaBaseUrl)
                .putString(KEY_OLLAMA_MODEL, config.ollamaModel)
                .putString(KEY_CUSTOM_URL, config.customBaseUrl)
                .putString(KEY_CUSTOM_KEY, SecretCipher.encrypt(config.customApiKey))
                .putString(KEY_CUSTOM_MODEL, config.customPrimaryModel)
                .putString(KEY_CUSTOM_FALLBACKS, config.customFallbackModels.joinToString("\n"))
                .putBoolean(KEY_TWO_PHASE_STREAMING, config.twoPhaseStreamingEnabled)
                .putString(KEY_ANALYSIS_MODEL, config.analysisModel)
                .putBoolean(KEY_ON_DEVICE_PHASE2, config.onDevicePhase2Enabled)
                .putBoolean(KEY_NATIVE_LANGUAGE_REGEN, config.nativeLanguageRegenEnabled)
                .apply()
        }
    }

    fun load(context: Context): LLMConfig? {
        return runCatching {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val providerName = prefs.getString(KEY_PROVIDER, null)
                ?: prefs.getString(KEY_PROVIDER_LEGACY, null)
            val hasAnyPersistedKey = providerName != null ||
                prefs.contains(KEY_GEMINI_KEY) ||
                prefs.contains(KEY_GEMINI_MODEL) ||
                prefs.contains(KEY_CUSTOM_KEY) ||
                prefs.contains(KEY_OLLAMA_ENABLED)
            if (!hasAnyPersistedKey) return null

            val defaults = LLMConfig()
            val rawGeminiKey = prefs.getString(KEY_GEMINI_KEY, defaults.geminiApiKey) ?: defaults.geminiApiKey
            val decryptedGeminiKey = SecretCipher.decrypt(rawGeminiKey)
            val provider = if (providerName != null) {
                runCatching { LLMProvider.valueOf(providerName) }
                    .getOrDefault(if (decryptedGeminiKey.isNotBlank()) LLMProvider.GEMINI else LLMProvider.NATIVE)
            } else {
                if (decryptedGeminiKey.isNotBlank()) LLMProvider.GEMINI else LLMProvider.NATIVE
            }

            val rawModel = prefs.getString(KEY_GEMINI_MODEL, defaults.geminiSelectedModel)
                ?.trim()
                .orEmpty()
            val migratedModel = if (rawModel.isBlank() || isDeprecatedGeminiModel(rawModel)) {
                defaults.geminiSelectedModel
            } else {
                rawModel
            }
            if (rawModel.isNotBlank() && migratedModel != rawModel) {
                // Persiste a migração para não reavaliar a seleção obsoleta a cada carregamento.
                runCatching { prefs.edit().putString(KEY_GEMINI_MODEL, migratedModel).apply() }
            }
            val rawAnalysisModel = prefs.getString(KEY_ANALYSIS_MODEL, defaults.analysisModel)
                ?.trim()
                .orEmpty()
            val migratedAnalysisModel = if (rawAnalysisModel.isBlank() || isDeprecatedGeminiModel(rawAnalysisModel)) {
                defaults.analysisModel
            } else {
                rawAnalysisModel
            }

            val rawFallbacks = prefs.getString(KEY_CUSTOM_FALLBACKS, null)
            val fallbacks = if (rawFallbacks != null) {
                rawFallbacks.split('\n')
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it !in DEPRECATED_GROQ_MODELS }
                    .ifEmpty { defaults.customFallbackModels }
            } else {
                defaults.customFallbackModels
            }

            val rawCustomKey = prefs.getString(KEY_CUSTOM_KEY, defaults.customApiKey) ?: defaults.customApiKey
            val decryptedCustomKey = SecretCipher.decrypt(rawCustomKey)

            if (SecretCipher.isKeyStoreAvailable()) {
                val geminiNeedsMigration = decryptedGeminiKey.isNotBlank() && !SecretCipher.isEncrypted(rawGeminiKey)
                val customNeedsMigration = decryptedCustomKey.isNotBlank() && !SecretCipher.isEncrypted(rawCustomKey)
                if (geminiNeedsMigration || customNeedsMigration) {
                    runCatching {
                        val editor = prefs.edit()
                        if (geminiNeedsMigration) {
                            editor.putString(KEY_GEMINI_KEY, SecretCipher.encrypt(decryptedGeminiKey))
                        }
                        if (customNeedsMigration) {
                            editor.putString(KEY_CUSTOM_KEY, SecretCipher.encrypt(decryptedCustomKey))
                        }
                        editor.apply()
                    }.onFailure { err ->
                        Log.w("LlmSettingsRepository", "Falha na migração de chaves para AndroidKeyStore: ${err.message}")
                    }
                }
            }

            LLMConfig(
                provider = provider,
                geminiApiKey = decryptedGeminiKey,
                geminiSelectedModel = migratedModel,
                allowCloudFallbackInNative = prefs.getBoolean(
                    KEY_ALLOW_CLOUD_FALLBACK,
                    defaults.allowCloudFallbackInNative
                ),
                ollamaEnabled = prefs.getBoolean(KEY_OLLAMA_ENABLED, defaults.ollamaEnabled),
                ollamaBaseUrl = prefs.getString(KEY_OLLAMA_URL, defaults.ollamaBaseUrl) ?: defaults.ollamaBaseUrl,
                ollamaModel = prefs.getString(KEY_OLLAMA_MODEL, defaults.ollamaModel) ?: defaults.ollamaModel,
                customBaseUrl = prefs.getString(KEY_CUSTOM_URL, defaults.customBaseUrl) ?: defaults.customBaseUrl,
                customApiKey = decryptedCustomKey,
                customPrimaryModel = prefs.getString(KEY_CUSTOM_MODEL, defaults.customPrimaryModel)
                    ?: defaults.customPrimaryModel,
                customFallbackModels = fallbacks,
                twoPhaseStreamingEnabled = prefs.getBoolean(
                    KEY_TWO_PHASE_STREAMING,
                    defaults.twoPhaseStreamingEnabled
                ),
                analysisModel = migratedAnalysisModel,
                onDevicePhase2Enabled = prefs.getBoolean(
                    KEY_ON_DEVICE_PHASE2,
                    defaults.onDevicePhase2Enabled
                ),
                nativeLanguageRegenEnabled = prefs.getBoolean(
                    KEY_NATIVE_LANGUAGE_REGEN,
                    defaults.nativeLanguageRegenEnabled
                )
            )
        }.getOrNull()
    }
}
