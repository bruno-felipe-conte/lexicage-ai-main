package com.example.core.tts

import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import java.io.File

@Immutable
enum class TtsMode(val displayLabel: String) {
    AUTO_HYBRID("Automático (Online → Offline)"),
    OFFLINE_ONLY("Sempre Offline"),
    ONLINE_ONLY("Apenas Online")
}

@Immutable
enum class OnlineTtsProvider(
    val wireId: String,
    val displayName: String,
    val shortBadge: String
) {
    GOOGLE_CLOUD("google_cloud", "Google Cloud TTS", "Chirp 3 HD / Neural2"),
    AZURE("azure", "Azure AI Speech", "Neural SSML"),
    GEMINI("gemini", "Gemini Native TTS", "2.5 Flash TTS");

    companion object {
        fun fromWireId(raw: String?): OnlineTtsProvider =
            entries.firstOrNull { it.wireId.equals(raw?.trim(), ignoreCase = true) } ?: GOOGLE_CLOUD
    }
}

@Immutable
data class TtsVoiceOption(
    val id: String,
    val label: String,
    val locale: String,
    val provider: OnlineTtsProvider,
    val isChirp3Hd: Boolean = false
)

@Immutable
enum class TtsLayer(val label: String) {
    IDLE("Pronto"),
    CACHE("Cache LRU"),
    ONLINE("Nuvem"),
    PIPER_OFFLINE("Piper Offline"),
    SYSTEM_TTS("Android TTS")
}

@Immutable
data class PiperModelSpec(
    val id: String,
    val locale: String,
    val displayName: String,
    val approxSizeMb: Int,
    val downloadUrl: String,
    val expectedSha256: String? = null,
    val modelFileName: String,
    val tokensFileName: String = "tokens.txt",
    val dataDirName: String = "espeak-ng-data"
)

@Immutable
sealed class PiperInstallState {
    @Immutable
    data object NotInstalled : PiperInstallState()

    @Immutable
    data class Downloading(val progressPercent: Int) : PiperInstallState()

    @Immutable
    data class Installed(val sizeBytes: Long) : PiperInstallState()

    @Immutable
    data class Error(val message: String) : PiperInstallState()
}

@Immutable
data class TtsSettings(
    val mode: TtsMode = TtsMode.AUTO_HYBRID,
    val onlineProvider: OnlineTtsProvider = OnlineTtsProvider.GOOGLE_CLOUD,
    val voiceId: String = "",
    val speed: Float = 1.0f,
    val geminiStylePrompt: String = "",
    val proxyBaseUrl: String = "",
    val proxyAuthToken: String = ""
)

@Immutable
data class TtsState(
    val isSpeaking: Boolean = false,
    val activeLayer: TtsLayer = TtsLayer.IDLE,
    val activeProviderLabel: String = "",
    val lastError: String? = null,
    val cacheSizeBytes: Long = 0L,
    val isPiperLoadedInRam: Boolean = false,
    val piperStates: Map<String, PiperInstallState> = emptyMap()
)

data class TtsRequest(
    val text: String,
    val locale: String = "",
    val mode: TtsMode = TtsMode.AUTO_HYBRID,
    val onlineProvider: OnlineTtsProvider = OnlineTtsProvider.GOOGLE_CLOUD,
    val voiceId: String = "",
    val speed: Float = 1.0f,
    val stylePrompt: String = ""
)

sealed class TtsAudioOutput {
    data class EncodedFile(
        val file: File,
        val mimeType: String,
        val applyPlayerSpeed: Boolean,
        val providerTag: String,
        val fromCache: Boolean = false
    ) : TtsAudioOutput()

    data class RawPcm(
        val samples: FloatArray,
        val sampleRate: Int,
        val providerTag: String = "piper_offline"
    ) : TtsAudioOutput()

    data class HandledBySystemTts(
        val providerTag: String = "system_tts",
        val deferredPlay: (suspend () -> Unit)? = null
    ) : TtsAudioOutput()
}

object VoiceCatalog {
    const val CHIRP3_MARKER = "Chirp3-HD"

    val piperModels: List<PiperModelSpec> = LanguageCatalog.allPiperSpecs.map { def ->
        PiperModelSpec(
            id = def.id,
            locale = def.locale,
            displayName = def.displayName,
            approxSizeMb = def.approxSizeMb,
            downloadUrl = def.downloadUrl,
            expectedSha256 = null,
            modelFileName = def.modelFileName
        )
    }

    val allVoices: List<TtsVoiceOption> = LanguageCatalog.allOnlineVoices.map { def ->
        TtsVoiceOption(
            id = def.id,
            label = def.label,
            locale = def.locale,
            provider = OnlineTtsProvider.fromWireId(def.providerWireId),
            isChirp3Hd = def.isChirp3Hd
        )
    }

    fun isChirp3HdVoice(voiceId: String): Boolean =
        voiceId.contains(CHIRP3_MARKER, ignoreCase = true)

    fun normalizeLocaleTag(rawLocale: String?): String {
        val clean = rawLocale?.trim().orEmpty()
        if (clean.isBlank()) return NativeLanguage.BCP47_CODE
        return LanguageCatalog.normalizeToBcp47(clean)
            ?: if (clean.contains("-")) clean else NativeLanguage.BCP47_CODE
    }

    fun voicesFor(provider: OnlineTtsProvider, locale: String): List<TtsVoiceOption> {
        if (provider == OnlineTtsProvider.GEMINI) {
            return allVoices.filter { it.provider == OnlineTtsProvider.GEMINI }
        }
        val normalized = normalizeLocaleTag(locale)
        val langPrefix = normalized.substringBefore('-').lowercase()
        val matching = allVoices.filter {
            it.provider == provider && it.locale.substringBefore('-').equals(langPrefix, ignoreCase = true)
        }
        return matching.ifEmpty {
            allVoices.filter { it.provider == provider && it.locale == NativeLanguage.BCP47_CODE }
        }
    }

    fun defaultVoiceId(provider: OnlineTtsProvider, locale: String): String =
        voicesFor(provider, locale).firstOrNull()?.id ?: when (provider) {
            OnlineTtsProvider.GOOGLE_CLOUD ->
                allVoices.firstOrNull { it.provider == OnlineTtsProvider.GOOGLE_CLOUD && it.locale == NativeLanguage.BCP47_CODE }?.id.orEmpty()
            OnlineTtsProvider.AZURE ->
                allVoices.firstOrNull { it.provider == OnlineTtsProvider.AZURE && it.locale == NativeLanguage.BCP47_CODE }?.id.orEmpty()
            OnlineTtsProvider.GEMINI ->
                allVoices.firstOrNull { it.provider == OnlineTtsProvider.GEMINI }?.id.orEmpty()
        }

    fun isVoiceCompatibleWithLocale(
        provider: OnlineTtsProvider,
        voiceId: String,
        locale: String
    ): Boolean {
        if (voiceId.isBlank()) return false
        if (provider == OnlineTtsProvider.GEMINI) return true
        val langPrefix = normalizeLocaleTag(locale).substringBefore('-').lowercase(java.util.Locale.ROOT)
        val spec = allVoices.firstOrNull { it.provider == provider && it.id.equals(voiceId, ignoreCase = true) }
        if (spec != null) {
            return spec.locale.substringBefore('-').lowercase(java.util.Locale.ROOT) == langPrefix
        }
        return voiceId.lowercase(java.util.Locale.ROOT).startsWith("$langPrefix-")
    }

    fun resolveVoiceId(
        provider: OnlineTtsProvider,
        preferredVoiceId: String,
        locale: String
    ): String = preferredVoiceId
        .takeIf { isVoiceCompatibleWithLocale(provider, it, locale) }
        ?: defaultVoiceId(provider, locale)

    fun piperModelForLocaleOrNull(locale: String): PiperModelSpec? {
        val normalized = normalizeLocaleTag(locale)
        return piperModels.firstOrNull {
            it.locale.substringBefore('-').equals(normalized.substringBefore('-'), ignoreCase = true)
        }
    }

    fun piperModelForLocale(locale: String): PiperModelSpec {
        return piperModelForLocaleOrNull(locale) ?: piperModels.first()
    }

    fun testPhraseForLocale(locale: String): String {
        return LanguageCatalog.entryOrNull(locale)?.ttsTestPhrase
            ?: "Olá! Vamos revisar este conceito passo a passo com o motor híbrido."
    }
}
