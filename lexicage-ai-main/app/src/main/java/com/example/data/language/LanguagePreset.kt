package com.example.data.language

import com.example.core.language.LanguageCatalog
import com.example.core.language.LanguageEntry
import com.example.core.language.NativeLanguage

data class LanguagePreset(
    val isoCode: String,
    val displayNamePt: String,
    val nativeName: String,
    val bcp47Locale: String,
    val tutorLanguageDirective: String,
    val stopwords: Set<String>,
    val flagEmoji: String = "🌐",
    val welcomeGreeting: String = "",
    val sampleWritingText: String = "",
    val supportsConjugationTable: Boolean = true,
    val digitalInkTag: String? = null
) {
    fun buildAudioHint(unusedLemmas: List<String>): String {
        val entry = LanguageCatalog.entryOrNull(bcp47Locale)
            ?: LanguageCatalog.entryOrNull(isoCode)
            ?: return ""
        return entry.buildAudioHint(unusedLemmas)
    }
}

/**
 * Adaptador de compatibilidade delegado integralmente ao [LanguageCatalog].
 * Não possui literais de idioma nem fallback implícito para italiano.
 */
object LanguagePresetRegistry {

    private fun LanguageEntry.toPreset(): LanguagePreset = LanguagePreset(
        isoCode = isoCode,
        displayNamePt = displayNamePt,
        nativeName = nativeName,
        bcp47Locale = bcp47Code,
        tutorLanguageDirective = tutorLanguageDirective,
        stopwords = stopwords,
        flagEmoji = flagEmoji,
        welcomeGreeting = welcomeGreeting,
        sampleWritingText = sampleWritingText,
        supportsConjugationTable = supportsConjugationTable,
        digitalInkTag = ocrTag
    )

    private val undeterminedPreset = LanguagePreset(
        isoCode = "und",
        displayNamePt = "Não definido",
        nativeName = NativeLanguage.DISPLAY_NAME_PT,
        bcp47Locale = NativeLanguage.BCP47_CODE,
        tutorLanguageDirective = "Conduza a conversa no idioma-alvo selecionado pelo aluno, com explicações em português brasileiro.",
        stopwords = emptySet(),
        flagEmoji = "🌐",
        welcomeGreeting = "",
        sampleWritingText = "",
        supportsConjugationTable = true,
        digitalInkTag = null
    )

    fun registerCustomProfiles(profiles: List<CustomLanguageProfile>) {
        LanguageCatalog.registerCustomProfiles(profiles)
    }

    fun clearCustomProfiles() {
        LanguageCatalog.clearCustomProfiles()
    }

    fun normalizeCode(raw: String?): String =
        LanguageCatalog.normalizeIsoCode(raw) ?: "und"

    fun normalizeToBcp47(raw: String?): String? =
        LanguageCatalog.normalizeToBcp47(raw)

    val allPresets: List<LanguagePreset>
        get() = LanguageCatalog.allStudyLanguages.map { it.toPreset() }

    fun allAvailablePresets(): List<LanguagePreset> =
        LanguageCatalog.allAvailableStudyLanguages().map { it.toPreset() }

    fun forCode(code: String?): LanguagePreset {
        val entry = LanguageCatalog.entryOrNull(code) ?: return undeterminedPreset
        return entry.toPreset()
    }

    fun isKnownLanguage(code: String?): Boolean =
        LanguageCatalog.isValidTargetLanguage(code)
}
