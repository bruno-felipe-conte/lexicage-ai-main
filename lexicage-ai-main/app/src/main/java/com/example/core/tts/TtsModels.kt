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
    EDGE_FREE("edge_free", "Voz Neural Gratuita", "Edge Neural HD"),
    GOOGLE_CLOUD("google_cloud", "Google Cloud TTS", "Chirp 3 HD / Neural2"),
    AZURE("azure", "Azure AI Speech", "Neural SSML"),
    GEMINI("gemini", "Gemini Native TTS", "2.5 Flash TTS");

    companion object {
        fun fromWireId(raw: String?): OnlineTtsProvider =
            entries.firstOrNull { it.wireId.equals(raw?.trim(), ignoreCase = true) } ?: EDGE_FREE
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
data class SpokenWordTiming(
    val text: String,
    val startChar: Int,
    val endChar: Int,
    val offsetMs: Long,
    val durationMs: Long
)

@Immutable
data class SpokenWordHighlight(
    val spokenText: String,
    val startChar: Int,
    val endChar: Int
)

@Immutable
data class TtsSettings(
    val mode: TtsMode = TtsMode.AUTO_HYBRID,
    val onlineProvider: OnlineTtsProvider = OnlineTtsProvider.EDGE_FREE,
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
    val piperStates: Map<String, PiperInstallState> = emptyMap(),
    val activeWordHighlight: SpokenWordHighlight? = null
)

data class TtsRequest(
    val text: String,
    val locale: String = "",
    val mode: TtsMode = TtsMode.AUTO_HYBRID,
    val onlineProvider: OnlineTtsProvider = OnlineTtsProvider.EDGE_FREE,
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
        val fromCache: Boolean = false,
        val wordTimings: List<SpokenWordTiming> = emptyList()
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

    private val edgeFreeVoices: List<TtsVoiceOption> = listOf(
        // 3 vozes padrão importadas do NexoMente (pt-BR)
        TtsVoiceOption("pt-BR-FranciscaNeural", "Francisca Neural (Padrão)", "pt-BR", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("pt-BR-AntonioNeural", "Antonio Neural (Didático)", "pt-BR", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("pt-BR-ThalitaMultilingualNeural", "Thalita Neural (Dinâmica)", "pt-BR", OnlineTtsProvider.EDGE_FREE),
        // Vozes neurais nativas verificadas para os 11 idiomas de estudo do app
        TtsVoiceOption("it-IT-ElsaNeural", "Elsa Neural (Natural)", "it-IT", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("it-IT-DiegoNeural", "Diego Neural", "it-IT", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("it-IT-IsabellaNeural", "Isabella Neural", "it-IT", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("en-US-AvaNeural", "Ava Neural (Natural)", "en-US", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("en-US-AndrewNeural", "Andrew Neural", "en-US", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("en-US-EmmaNeural", "Emma Neural", "en-US", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("es-ES-ElviraNeural", "Elvira Neural (Natural)", "es-ES", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("es-ES-AlvaroNeural", "Alvaro Neural", "es-ES", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("es-ES-XimenaNeural", "Ximena Neural", "es-ES", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("fr-FR-YvetteNeural", "Yvette Neural (Natural)", "fr-FR", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("fr-FR-YvesNeural", "Yves Neural", "fr-FR", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("de-DE-TanjaNeural", "Tanja Neural (Natural)", "de-DE", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("de-DE-ChristophNeural", "Christoph Neural", "de-DE", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("ja-JP-NanamiNeural", "Nanami Neural (Natural)", "ja-JP", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("ja-JP-KeitaNeural", "Keita Neural", "ja-JP", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("pt-PT-RaquelNeural", "Raquel Neural (Natural)", "pt-PT", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("pt-PT-DuarteNeural", "Duarte Neural", "pt-PT", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("ru-RU-SvetlanaNeural", "Svetlana Neural (Natural)", "ru-RU", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("ru-RU-DmitryNeural", "Dmitry Neural", "ru-RU", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("zh-CN-XiaoxiaoNeural", "Xiaoxiao Neural (Natural)", "zh-CN", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("zh-CN-YunxiNeural", "Yunxi Neural", "zh-CN", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("zh-CN-XiaoyiNeural", "Xiaoyi Neural", "zh-CN", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("nb-NO-PernilleNeural", "Pernille Neural (Natural)", "nb-NO", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("nb-NO-FinnNeural", "Finn Neural", "nb-NO", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("th-TH-PremwadeeNeural", "Premwadee Neural (Natural)", "th-TH", OnlineTtsProvider.EDGE_FREE),
        TtsVoiceOption("th-TH-NiwatNeural", "Niwat Neural", "th-TH", OnlineTtsProvider.EDGE_FREE)
    )

    val allVoices: List<TtsVoiceOption> = edgeFreeVoices + LanguageCatalog.allOnlineVoices.map { def ->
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
            OnlineTtsProvider.EDGE_FREE ->
                allVoices.firstOrNull { it.provider == OnlineTtsProvider.EDGE_FREE && it.locale == NativeLanguage.BCP47_CODE }?.id
                    ?: "pt-BR-FranciscaNeural"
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
