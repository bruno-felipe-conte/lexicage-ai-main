package com.example.model

import androidx.compose.runtime.Immutable

/**
 * High-density Vocabolario Item for the 5.000 most frequent Italian words
 */
@Immutable
data class VocabolarioItem(
    val id: String,
    val lemma: String,
    val translationPt: String,
    val pos: String, // "sostantivo", "verbo", "aggettivo", "avverbio", "preposizione", "congiunzione"
    val genderPlural: String, // e.g. "m. (pl. -i)", "f. (pl. -e)", "v. irreg."
    val ipa: String, // Phonetic transcription e.g. "/ˈtɛm.po/"
    val levelTemple: String, // "Templo 1 (A1)", "Templo 2 (A2)", "Templo 3 (B1)", "Templo 4 (B2)", "Templo 5 (C1)"
    val exampleSentenceIt: String,
    val exampleSentencePt: String,
    val isFavorite: Boolean = false,
    val isDifficult: Boolean = false,
    val frequencyRank: Int = 1
)

/**
 * User vocabulary tier based on mastered count
 */
enum class VocabolarioTier(val title: String, val threshold: Int, val badge: String) {
    NOVIZIO("Novizio", 0, "🌱"),
    APPRENDISTA("Apprendista", 15, "📜"),
    VIAGGIATORE("Viaggiatore", 40, "🧭"),
    ERUDITO("Erudito", 80, "🏛️"),
    FILOSOFO("Filosofo", 150, "👑");

    companion object {
        fun fromCount(count: Int): VocabolarioTier {
            return entries.lastOrNull { count >= it.threshold } ?: NOVIZIO
        }
    }
}

/**
 * Imitazione / Speech Shadowing Item
 */
@Immutable
data class ImitazioneItem(
    val id: String,
    val italianSentence: String,
    val translationPt: String,
    val contextInfo: String,
    val ipa: String,
    val xpReward: Int = 25,
    val audioDurationSec: Float = 2.5f
)

/**
 * FSRS-4.5 Rating
 */
enum class FSRSRating(val label: String, val value: Int) {
    AGAIN("Novamente", 1),
    HARD("Difícil", 2),
    GOOD("Bom", 3),
    EASY("Fácil", 4)
}

/**
 * Study Mode for FSRS Flashcards
 */
enum class FSRSStudyMode(val label: String, val badge: String) {
    NORMAL("Normal (Alvo → PT)", "Alvo→PT"),
    REVERSE("Reverso (PT → Alvo)", "PT→Alvo"),
    CONTEXT("Contexto (Lacuna)", "🧩"),
    LISTENING("Escuta (Áudio 1º)", "🎧"),
    SPELLING("Escrita (Spelling)", "✍️"),
    SURVIVAL("Sobrevivência (5s)", "⚡"),
    MIXED("Misto (Adaptativo)", "🎯");

    fun labelFor(targetLanguage: String?): String {
        val entry = com.example.core.language.LanguageCatalog.entryOrNull(targetLanguage)
        return when (this) {
            NORMAL -> if (entry != null) "Normal (${entry.isoCode.uppercase()} → PT)" else label
            REVERSE -> if (entry != null) "Reverso (PT → ${entry.isoCode.uppercase()})" else label
            else -> label
        }
    }

    fun badgeFor(targetLanguage: String?): String {
        val entry = com.example.core.language.LanguageCatalog.entryOrNull(targetLanguage)
        val nativeFlag = com.example.core.language.NativeLanguage.FLAG_EMOJI
        return when (this) {
            NORMAL -> if (entry != null) "${entry.flagEmoji}→$nativeFlag" else badge
            REVERSE -> if (entry != null) "$nativeFlag→${entry.flagEmoji}" else badge
            else -> badge
        }
    }
}

/**
 * FSRS Card Model implementing FSRS-4.5 spaced repetition fields
 */
@Immutable
data class FSRSCard(
    val id: String,
    val lemma: String,
    val translation: String,
    val pos: String,
    val ipa: String,
    val exampleSentence: String,
    val exampleTranslation: String,
    val culturalNote: String,
    val templeNumber: Int = 1,
    val deckTag: String = "Top 500", // "Top 500", "Falsos Cognatos", "Verbos Irregulares", "Geral"
    // FSRS 4.5 Parameters
    val stability: Double = 1.0,
    val difficulty: Double = 5.0,
    val retrievability: Double = 1.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReview: Long = 0L,
    val nextReview: Long = System.currentTimeMillis(),
    val isSuspended: Boolean = false,
    val buriedUntilEpochDay: Long = 0L,
    val isIgnored: Boolean = false,
    val mnemonicText: String = "",
    val sourceOrigin: String = "DOCUMENT",
    /** PL4a: documento de origem do lema (deck "Desta conversa"). */
    val documentoId: String = ""
) {
    /**
     * PL2: card extraído ainda não enriquecido (tradução = a própria palavra ou frase placeholder).
     * Nos modos Reverso, Contexto e Escrita a resposta estaria na pergunta — esses cards saem da fila.
     */
    val isPlaceholderTranslation: Boolean
        get() = translation.isBlank() ||
            translation.trim().equals(lemma.trim(), ignoreCase = true) ||
            exampleSentence.startsWith("Praticar o termo", ignoreCase = true) ||
            exampleSentence.startsWith("Termo em estudo:", ignoreCase = true)
}

/**
 * PL4a: contexto com que um plugin foi aberto a partir do chat (`@plugin`, "+", top bar).
 * Permite ao workspace oferecer o recorte "Desta conversa" em vez do léxico global.
 */
@Immutable
data class PluginLaunchContext(
    val conversaId: String? = null,
    val documentIds: Set<String> = emptySet(),
    val documentTitle: String? = null,
    val recentWords: List<String> = emptyList(),
    val topicHint: String? = null,
    val sourceIntentText: String? = null
) {
    val hasDocuments: Boolean get() = documentIds.isNotEmpty()
    val hasRecentWords: Boolean get() = recentWords.isNotEmpty()
}

/** Modos em que um card placeholder (PL2) não pode ser estudado. */
val FSRSStudyMode.requiresRealTranslation: Boolean
    get() = this == FSRSStudyMode.REVERSE || this == FSRSStudyMode.CONTEXT || this == FSRSStudyMode.SPELLING

/**
 * Turn of Dialoghi Contextual Simulation
 */
@Immutable
data class DialogoTurno(
    val speaker: String,
    val speakerAvatar: String, // emoji or avatar
    val fraseIt: String,
    val frasePt: String,
    val hasChallenge: Boolean = false,
    val challengeQuestion: String = "",
    val challengeOptions: List<String> = emptyList(),
    val correctOptionIndex: Int = -1,
    val explanation: String = ""
)

/**
 * Contextual Conversation Scenario
 */
@Immutable
data class DialogoScenario(
    val id: String,
    val title: String,
    val context: String,
    val level: String, // "A1 (Base)", "A2 (Turista)", "B1 (Autônomo)"
    val location: String,
    val turni: List<DialogoTurno>,
    val xpTotal: Int = 100
)
