package com.example.core.tts

import android.content.Context
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.data.security.SecretCipher
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Persistência segura das preferências de voz híbrida (`lexicage_tts_prefs`).
 * Tokens opcionais do proxy são criptografados em repouso via [SecretCipher].
 */
object TtsSettingsRepository {

    private const val PREFS_NAME = "lexicage_tts_prefs"
    private const val KEY_MODE = "tts_mode"
    private const val KEY_PROVIDER = "online_provider"
    private const val KEY_VOICE_ID = "voice_id"
    private const val KEY_SPEED = "speech_speed"
    private const val KEY_STYLE_PROMPT = "gemini_style_prompt"
    private const val KEY_PROXY_URL = "proxy_base_url"
    private const val KEY_PROXY_TOKEN = "proxy_auth_token"

    fun isValidProxyUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return true
        val parsed = trimmed.toHttpUrlOrNull() ?: return false
        if (parsed.host.isBlank()) return false
        if (parsed.scheme == "https") return true
        // Loopback local permitido explicitamente em res/xml/network_security_config.xml
        return parsed.scheme == "http" &&
            parsed.host in setOf("localhost", "127.0.0.1", "10.0.2.2")
    }

    fun normalizeProxyEndpoint(rawUrl: String): String {
        val clean = rawUrl.trim().trimEnd('/')
        if (clean.isBlank()) return ""
        return if (clean.endsWith("/api/tts", ignoreCase = true)) clean else "$clean/api/tts"
    }

    fun save(context: Context, settings: TtsSettings) {
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-TTS-PREFS-IO",
            operation = "TtsSettingsRepository.save",
            userMessage = "Falha ao salvar preferências de voz.",
            severity = ErrorSeverity.WARN
        ) {
            val safeProxy = if (isValidProxyUrl(settings.proxyBaseUrl)) settings.proxyBaseUrl.trim() else ""
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_MODE, settings.mode.name)
                .putString(KEY_PROVIDER, settings.onlineProvider.wireId)
                .putString(KEY_VOICE_ID, settings.voiceId.trim())
                .putFloat(KEY_SPEED, settings.speed.coerceIn(0.8f, 1.5f))
                .putString(KEY_STYLE_PROMPT, settings.geminiStylePrompt.trim())
                .putString(KEY_PROXY_URL, safeProxy)
                .putString(KEY_PROXY_TOKEN, SecretCipher.encrypt(settings.proxyAuthToken))
                .apply()
        }
    }

    fun load(context: Context): TtsSettings {
        return AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-TTS-PREFS-IO",
            operation = "TtsSettingsRepository.load",
            userMessage = "Falha ao carregar preferências de voz; usando padrão.",
            severity = ErrorSeverity.WARN
        ) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val defaults = TtsSettings()
            val mode = prefs.getString(KEY_MODE, defaults.mode.name)
                ?.let { runCatching { TtsMode.valueOf(it) }.getOrNull() }
                ?: defaults.mode
            val provider = OnlineTtsProvider.fromWireId(prefs.getString(KEY_PROVIDER, defaults.onlineProvider.wireId))
            val defaultLocale = com.example.core.language.StudyLanguageSettings
                .getInstance(context)
                .getTargetLanguageSync()
                ?: com.example.core.language.NativeLanguage.BCP47_CODE
            val voiceId = prefs.getString(KEY_VOICE_ID, defaults.voiceId)?.trim().orEmpty()
                .ifBlank { VoiceCatalog.defaultVoiceId(provider, defaultLocale) }
            val speed = prefs.getFloat(KEY_SPEED, defaults.speed).coerceIn(0.8f, 1.5f)
            val stylePrompt = prefs.getString(KEY_STYLE_PROMPT, defaults.geminiStylePrompt)?.trim().orEmpty()
            val proxyUrl = prefs.getString(KEY_PROXY_URL, defaults.proxyBaseUrl)?.trim().orEmpty()
                .takeIf { isValidProxyUrl(it) }.orEmpty()
            val rawToken = prefs.getString(KEY_PROXY_TOKEN, "") ?: ""
            val token = SecretCipher.decrypt(rawToken)
            TtsSettings(
                mode = mode,
                onlineProvider = provider,
                voiceId = voiceId,
                speed = speed,
                geminiStylePrompt = stylePrompt,
                proxyBaseUrl = proxyUrl,
                proxyAuthToken = token
            )
        }.getOrDefault(TtsSettings())
    }
}
