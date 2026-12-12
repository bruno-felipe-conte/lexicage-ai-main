package com.example.core.language

import java.util.Locale

/**
 * Idioma nativo fixo da aplicação (Parte A / E49).
 * Toda UI, instruções, traduções, dicas e explicações do tutor usam português brasileiro.
 */
object NativeLanguage {
    const val BCP47_CODE: String = "pt-BR"
    const val ISO_CODE: String = "pt"
    const val DISPLAY_NAME_PT: String = "português brasileiro"
    const val UI_LABEL_PT: String = "Português (Brasil)"
    const val FLAG_EMOJI: String = "🇧🇷"
    val LOCALE: Locale = Locale.forLanguageTag(BCP47_CODE)
}
