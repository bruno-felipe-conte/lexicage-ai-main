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

    private val DEPRECATED_GEMINI_MODELS = setOf(
        "gemini-2.0-flash",
        "gemini-2.0-flash-001",
        "gemini-2.0-pro",
        "gemini-1.5-flash",
        "gemini-1.5-pro"
    )

    private val DEPRECATED_GROQ_MODELS = setOf(
        "mixtral-8x7b-32768",
        "gemma2-9b-it"
    )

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
            val migratedModel = if (rawModel.isBlank() || rawModel in DEPRECATED_GEMINI_MODELS) {
                defaults.geminiSelectedModel
            } else {
                rawModel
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
                )
            )
        }.getOrNull()
    }
}
