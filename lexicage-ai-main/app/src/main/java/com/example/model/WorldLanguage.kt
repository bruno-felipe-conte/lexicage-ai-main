package com.example.model

import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import com.example.core.language.LanguageEntry

@Immutable
data class WorldLanguage(
    val code: String,
    val namePt: String,
    val nameNative: String,
    val flagEmoji: String,
    val speakersEstimate: String,
    val sampleLiterature: String,
    val isCustom: Boolean = false
) {
    companion object {
        private fun LanguageEntry.toWorldLanguage(): WorldLanguage = WorldLanguage(
            code = bcp47Code,
            namePt = displayNamePt,
            nameNative = nativeName,
            flagEmoji = flagEmoji,
            speakersEstimate = speakersEstimate,
            sampleLiterature = sampleLiteratureTitle
        )

        val TOP_10_WORLD_LANGUAGES: List<WorldLanguage> = listOf(
            WorldLanguage(
                code = "en-US",
                namePt = "Inglês",
                nameNative = "English",
                flagEmoji = "🇺🇸",
                speakersEstimate = "1.5 Bilhões",
                sampleLiterature = "The Great Gatsby - F. Scott Fitzgerald"
            ),
            WorldLanguage(
                code = "zh",
                namePt = "Mandarim (Chinês)",
                nameNative = "中文",
                flagEmoji = "🇨🇳",
                speakersEstimate = "1.1 Bilhões",
                sampleLiterature = "红楼梦 (O Sonho da Câmara Vermelha) - Cao Xueqin"
            ),
            WorldLanguage(
                code = "hi",
                namePt = "Hindi",
                nameNative = "हिन्दी",
                flagEmoji = "🇮🇳",
                speakersEstimate = "602 Milhões",
                sampleLiterature = "गोदान (Godan) - Munshi Premchand"
            ),
            WorldLanguage(
                code = "es-ES",
                namePt = "Espanhol",
                nameNative = "Español",
                flagEmoji = "🇪🇸",
                speakersEstimate = "559 Milhões",
                sampleLiterature = "Cien Años de Soledad - Gabriel García Márquez"
            ),
            WorldLanguage(
                code = "fr-FR",
                namePt = "Francês",
                nameNative = "Français",
                flagEmoji = "🇫🇷",
                speakersEstimate = "312 Milhões",
                sampleLiterature = "Le Petit Prince - Antoine de Saint-Exupéry"
            ),
            WorldLanguage(
                code = "ar",
                namePt = "Árabe Padrão",
                nameNative = "العربية",
                flagEmoji = "🇸🇦",
                speakersEstimate = "274 Milhões",
                sampleLiterature = "ألف ليلة وليلة (As Mil e Uma Noites)"
            ),
            WorldLanguage(
                code = "bn",
                namePt = "Bengali",
                nameNative = "বাংলা",
                flagEmoji = "🇧🇩",
                speakersEstimate = "273 Milhões",
                sampleLiterature = "গীতাঞ্জলি (Gitanjali) - Rabindranath Tagore"
            ),
            WorldLanguage(
                code = "pt-PT",
                namePt = "Português",
                nameNative = "Português",
                flagEmoji = "🇵🇹",
                speakersEstimate = "264 Milhões",
                sampleLiterature = "Os Maias - Eça de Queirós"
            ),
            WorldLanguage(
                code = "ru",
                namePt = "Russo",
                nameNative = "Русский",
                flagEmoji = "🇷🇺",
                speakersEstimate = "255 Milhões",
                sampleLiterature = "Война и мир (Guerra e Paz) - Lev Tolstói"
            ),
            WorldLanguage(
                code = "ur",
                namePt = "Urdu",
                nameNative = "اردو",
                flagEmoji = "🇵🇰",
                speakersEstimate = "232 Milhões",
                sampleLiterature = "دیوان غالب (Diwan-e-Ghalib) - Mirza Ghalib"
            )
        )

        val OTHER_FEATURED_LANGUAGES: List<WorldLanguage> by lazy {
            LanguageCatalog.allStudyLanguages
                .filter { it.isoCode in setOf("de", "ja", "it") }
                .map { it.toWorldLanguage() }
        }
    }
}
