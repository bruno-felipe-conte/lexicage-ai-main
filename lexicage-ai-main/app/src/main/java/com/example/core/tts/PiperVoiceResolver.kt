package com.example.core.tts

import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import java.util.Locale

/**
 * Resolvedor de voz Piper e Locale por idioma-alvo sem editar `PiperModelDownloadWorker.kt` (BUR-14 / A7).
 */
object PiperVoiceResolver {

    fun recommendedModelFor(targetLanguage: String?): PiperModelSpec? {
        val entry = LanguageCatalog.entryOrNull(targetLanguage) ?: return null
        val specId = entry.recommendedPiperSpecId ?: return null
        return VoiceCatalog.piperModels.firstOrNull { it.id == specId }
    }

    fun resolveLocale(targetLanguage: String?): Locale {
        return LanguageCatalog.localeOrNull(targetLanguage) ?: NativeLanguage.LOCALE
    }

    fun resolveBcp47Tag(targetLanguage: String?): String {
        return LanguageCatalog.entryOrNull(targetLanguage)?.bcp47Code ?: NativeLanguage.BCP47_CODE
    }
}
