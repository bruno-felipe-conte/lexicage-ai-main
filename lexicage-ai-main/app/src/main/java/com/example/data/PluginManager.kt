package com.example.data

import androidx.compose.runtime.Immutable

enum class PluginCategory(val labelPt: String) {
    STUDY_TOOL("Estudo"),
    AUDIO_IMMERSION("Áudio"),
    CONNECTOR("Conectores")
}

enum class PluginPermission(val labelPt: String, val badgeCode: String) {
    READ_LEXICON("Leitura do Léxico", "READ_LEMMAS"),
    MUTATE_3PLUS2_STAGE("Avanço Retenção 3+2", "WRITE_RETENTION_STAGE"),
    LOCAL_STORAGE_SAF("Arquivos Locais (SAF)", "FILE_EXPORT"),
    NETWORK_WEBHOOK("Sincronia em Rede", "NETWORK_SYNC"),
    AUDIO_PLAYBACK("Áudio & Prosódia", "AUDIO_TTS"),
    AUDIO_MIC("Microfone (STT)", "AUDIO_MIC")
}

enum class InstallState(val statusPt: String) {
    NOT_INSTALLED("Disponível"),
    DOWNLOADING("Baixando..."),
    INSTALLED("Instalado")
}

enum class PluginLifecycleState {
    AVAILABLE,
    DOWNLOADING,
    INSTALLED,
    INITIALIZED
}

enum class PluginStatus(val labelPt: String) {
    STABLE("Estável"),
    EXPERIMENTAL("Beta")
}

@Immutable
data class PluginDescriptor(
    val id: String,
    val namePt: String,
    val shortBadgePt: String,
    val descriptionPt: String,
    val iconGlyph: String,
    val category: PluginCategory,
    val version: String,
    val sizeKb: Int,
    val permissions: Set<PluginPermission>,
    val installState: InstallState = InstallState.NOT_INSTALLED,
    val lifecycleState: PluginLifecycleState = PluginLifecycleState.AVAILABLE,
    val downloadProgress: Float = 0f,
    val isPinnedToTopBar: Boolean = true,
    val status: PluginStatus = PluginStatus.STABLE,
    val supportedLanguages: Set<String>? = null,
    val isCuratedItalianOnly: Boolean = false,
    val isExperimental: Boolean = false
) {
    val isInstalled: Boolean get() = installState == InstallState.INSTALLED
    val isAvailable: Boolean get() = installState == InstallState.NOT_INSTALLED
    val isDownloading: Boolean get() = installState == InstallState.DOWNLOADING
    val isLifecycleInitialized: Boolean get() = lifecycleState == PluginLifecycleState.INITIALIZED
    val effectiveStatus: PluginStatus
        get() = if (isExperimental) PluginStatus.EXPERIMENTAL else status
    val effectiveSupportedLanguages: Set<String>?
        get() = supportedLanguages ?: if (isCuratedItalianOnly) {
            setOf(com.example.core.language.LanguageCatalog.italianIsoCode)
        } else null

    fun title(@Suppress("UNUSED_PARAMETER") lang: AppLanguage = AppLanguage.PT): String = namePt
    fun shortBadge(@Suppress("UNUSED_PARAMETER") lang: AppLanguage = AppLanguage.PT): String = shortBadgePt
    fun description(@Suppress("UNUSED_PARAMETER") lang: AppLanguage = AppLanguage.PT): String = descriptionPt
    fun statusLabel(@Suppress("UNUSED_PARAMETER") lang: AppLanguage = AppLanguage.PT): String = installState.statusPt
}

typealias PluginItem = PluginDescriptor

@Immutable
data class ItalianArticleSample(
    val id: String,
    val title: String,
    val level: String,
    val category: String,
    val content: String
)

@Immutable
data class LyricTimedToken(
    val w: String,
    val t: Double,
    val blank: Boolean = false
)

@Immutable
data class LyricTrackSample(
    val id: String,
    val title: String,
    val artistOrSource: String,
    val tokens: List<LyricTimedToken>,
    val audioUri: String? = null
)

@Immutable
data class SocraticScenario(
    val id: String,
    val titlePt: String,
    val titleIt: String,
    val personaName: String,
    val openingPromptIt: String,
    val openingTranslationPt: String
)

@Immutable
data class ShadowingDrill(
    val id: String,
    val focusTitle: String,
    val minimalPair: String,
    val phoneticTip: String,
    val italianSentence: String,
    val targetLemma: String
)

typealias PluginManager = PluginRegistry
