package com.example.core.language

import androidx.compose.runtime.Immutable
import com.example.data.language.CustomLanguageProfile
import com.example.model.ParagrafoStoria
import com.example.model.ParolaGlossario
import com.example.model.StoriaItem
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

@Immutable
data class CatalogSpellingRule(
    val pattern: Regex,
    val originalSnippetExtractor: (MatchResult) -> String,
    val correctedReplacement: (MatchResult) -> String,
    val explanationPt: String
)

@Immutable
data class CatalogVoiceDef(
    val id: String,
    val label: String,
    val locale: String,
    val providerWireId: String,
    val isChirp3Hd: Boolean = false
)

@Immutable
data class CatalogPiperSpecDef(
    val id: String,
    val locale: String,
    val displayName: String,
    val approxSizeMb: Int,
    val downloadUrl: String,
    val modelFileName: String
)

@Immutable
data class CatalogArticleSample(
    val id: String,
    val title: String,
    val level: String,
    val category: String,
    val content: String
)

@Immutable
data class CatalogLyricToken(
    val word: String,
    val timestampSec: Double,
    val blank: Boolean = false
)

@Immutable
data class CatalogLyricSample(
    val id: String,
    val title: String,
    val subtitle: String,
    val tokens: List<CatalogLyricToken>
)

@Immutable
data class CatalogSocraticScenario(
    val id: String,
    val titlePt: String,
    val titleTarget: String,
    val personaName: String,
    val openingPromptTarget: String,
    val openingTranslationPt: String
)

@Immutable
data class CatalogShadowingDrill(
    val id: String,
    val focusTitle: String,
    val minimalPair: String,
    val phoneticTip: String,
    val targetSentence: String,
    val targetLemma: String
)

@Immutable
data class CatalogImitazioneDrill(
    val id: String,
    val targetSentence: String,
    val ipa: String,
    val translationPt: String,
    val contextInfo: String,
    val xpReward: Int,
    val audioDurationSec: Float
)

@Immutable
data class CatalogDemoLemmaSeed(
    val id: String,
    val lemma: String,
    val pos: String,
    val translation: String,
    val textShare: Double,
    val globalUtility: Int,
    val priorityScore: Double,
    val tier: String,
    val retentionState: Int,
    val exampleSentence: String,
    val clozeSentence: String,
    val isPastDue: Boolean = false,
    val intervalDays: Int = 1,
    val repetitions: Int = 0,
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val variations: List<Pair<String, Int>> = emptyList()
)

@Immutable
data class CatalogDemoSeed(
    val fileName: String,
    val totalWords: Int,
    val text: String,
    val lemmas: List<CatalogDemoLemmaSeed>
)

@Immutable
data class LanguageEntry(
    val bcp47Code: String,
    val isoCode: String,
    val namePtBr: String,
    val displayNamePt: String,
    val nativeName: String,
    val flagEmoji: String,
    val speakersEstimate: String,
    val ocrTag: String,
    val recommendedPiperSpecId: String? = null,
    val supportsCefr: Boolean = true,
    val supportsConjugationTable: Boolean = true,
    val stopwords: Set<String> = emptySet(),
    val trivialGlossWords: Set<String> = emptySet(),
    val detectionMarkers: Set<String> = emptySet(),
    val detectionStrongMarkers: Set<String> = emptySet(),
    val elisionPrefixPattern: Regex? = null,
    val morphologyForms: Map<String, String> = emptyMap(),
    val frequencyRank: Map<String, Int> = emptyMap(),
    val localDictionaryPt: Map<String, String> = emptyMap(),
    val spellingRules: List<CatalogSpellingRule> = emptyList(),
    val sampleLiteratureTitle: String,
    val sampleDocFileName: String,
    val welcomeGreeting: String,
    val sampleWritingText: String,
    val ttsTestPhrase: String,
    val tutorLanguageDirective: String,
    val audioHints: Triple<String, String, String>,
    val essentialTetrisWords: List<String> = emptyList(),
    val curatedArticles: List<CatalogArticleSample> = emptyList(),
    val curatedLyrics: List<CatalogLyricSample> = emptyList(),
    val socraticScenarios: List<CatalogSocraticScenario> = emptyList(),
    val shadowingDrills: List<CatalogShadowingDrill> = emptyList(),
    val imitazioneDrills: List<CatalogImitazioneDrill> = emptyList()
) {
    val ttsLocale: Locale get() = Locale.forLanguageTag(bcp47Code)
    val sttLocaleTag: String get() = bcp47Code
    val isNoSpaceScript: Boolean get() = isoCode in setOf("ja", "zh", "th", "km", "lo", "my")

    fun buildAudioHint(unusedLemmas: List<String>): String = when {
        unusedLemmas.size >= 2 -> audioHints.first.format(unusedLemmas[0], unusedLemmas[1])
        unusedLemmas.isNotEmpty() -> audioHints.second.format(unusedLemmas[0])
        else -> audioHints.third
    }
}

/**
 * Única fonte da verdade de idiomas do LexiCage AI (RF-120 / Parte A).
 * Todos os literais específicos de idioma (inclusive italiano) ficam confinados aqui.
 * Não há idioma-alvo padrão nem fallback implícito para italiano.
 */
object LanguageCatalog {

    private val enEntry = LanguageEntry(
        bcp47Code = "en-US",
        isoCode = "en",
        namePtBr = "inglês",
        displayNamePt = "Inglês",
        nativeName = "English",
        flagEmoji = "🇺🇸",
        speakersEstimate = "1.5 Bilhões",
        ocrTag = "en-US",
        supportsCefr = true,
        stopwords = setOf(
            "the", "and", "that", "have", "for", "not", "with", "you", "this", "but", "his", "from", "they",
            "say", "her", "she", "will", "one", "all", "would", "there", "their", "what", "out", "about", "who",
            "get", "which", "when", "make", "can", "like", "time", "just", "him", "know", "take", "into", "your",
            "some", "could", "them", "see", "other", "than", "then", "now", "only", "come", "its", "over", "also",
            "are", "was", "were", "been", "being", "has", "had", "does", "did"
        ),
        trivialGlossWords = setOf("the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "of", "is", "are", "was"),
        detectionMarkers = setOf(
            "the", "and", "that", "have", "for", "not", "with", "you", "this", "but", "from", "they",
            "would", "there", "their", "what", "about", "which", "when", "could", "into", "your",
            "were", "been", "being", "where", "should", "through", "between", "because", "while", "is", "are"
        ),
        detectionStrongMarkers = setOf("the", "and", "with", "this", "that"),
        sampleLiteratureTitle = "The Great Gatsby - F. Scott Fitzgerald",
        sampleDocFileName = "The Great Gatsby - Chapter 1.pdf",
        welcomeGreeting = "Hello! I am your LexiCage tutor. What would you like to talk about today?",
        sampleWritingText = "Today I go to school in a big hurry because I forgot the book on the table of my house.",
        ttsTestPhrase = "Hello! This is a quick check of the LexiCage AI hybrid voice engine.",
        tutorLanguageDirective = "Conduza a prática no idioma inglês (en-US). Responda sempre em inglês natural adequado ao nível do aluno.",
        audioHints = Triple(
            "Here are two target words: '%1\$s' and '%2\$s'. Try using one of them in a sentence.",
            "Try using the word '%1\$s' in your next reply.",
            "You have already practiced all target words for today! Great job."
        ),
        essentialTetrisWords = listOf(
            "hello", "thanks", "house", "book", "time", "friend", "water", "bread",
            "day", "night", "speak", "go", "make", "want", "know", "think",
            "work", "city", "street", "school", "always", "today", "good", "world"
        )
    )

    private val esEntry = LanguageEntry(
        bcp47Code = "es-ES",
        isoCode = "es",
        namePtBr = "espanhol",
        displayNamePt = "Espanhol",
        nativeName = "Español",
        flagEmoji = "🇪🇸",
        speakersEstimate = "559 Milhões",
        ocrTag = "es",
        supportsCefr = true,
        stopwords = setOf(
            "que", "los", "las", "del", "una", "uno", "unos", "unas", "con", "para", "por", "como", "más", "mas",
            "pero", "fue", "son", "sus", "ese", "esa", "este", "esta", "esto", "tiene", "tienen", "estar", "está",
            "era", "eran", "muy", "también", "tambien", "entre", "sobre", "sin", "cuando", "donde", "porque",
            "entonces", "todavía", "todavia", "ahora", "después", "despues", "antes", "mismo", "misma", "todo",
            "toda", "todos", "todas", "otro", "otra", "otros", "otras", "nosotros", "ellos", "ellas", "haber", "hay"
        ),
        trivialGlossWords = setOf("el", "la", "los", "las", "un", "una", "y", "o", "pero", "de", "en", "a", "con"),
        detectionMarkers = setOf(
            "los", "las", "del", "pero", "muy", "más", "también", "tambien", "nosotros", "vosotros",
            "ellos", "ellas", "hay", "con", "para", "una", "unos", "unas", "este", "esta", "esto",
            "ese", "esa", "eso", "porque", "cuando", "donde", "siempre", "ahora", "después",
            "despues", "sin", "sobre", "entre", "fue", "fueron", "está", "están", "tiene", "tienen",
            "y", "el", "la", "en"
        ),
        detectionStrongMarkers = setOf("los", "las", "pero", "muy", "hay", "nosotros", "y"),
        sampleLiteratureTitle = "Cien Años de Soledad - Gabriel García Márquez",
        sampleDocFileName = "Cien Años de Soledad - Cap. 1.pdf",
        welcomeGreeting = "¡Hola! Soy tu tutor LexiCage. ¿De qué te gustaría hablar hoy?",
        sampleWritingText = "Hoy voy a la escuela con mucha prisa porque olvidé el libro sobre la mesa de mi casa.",
        ttsTestPhrase = "¡Hola! Esta es una prueba del motor de voz híbrido de LexiCage AI.",
        tutorLanguageDirective = "Conduza a prática no idioma espanhol (es-ES). Responda sempre em espanhol natural adequado ao nível do aluno.",
        audioHints = Triple(
            "Aquí tienes dos palabras de la meta: '%1\$s' y '%2\$s'. Intenta formular una frase con una de ellas.",
            "Intenta utilizar la palabra '%1\$s' en tu próxima respuesta.",
            "¡Ya has practicado todas las palabras de hoy! Excelente trabajo."
        ),
        essentialTetrisWords = listOf(
            "hola", "gracias", "casa", "libro", "tiempo", "amigo", "agua", "pan",
            "día", "noche", "hablar", "ir", "hacer", "querer", "poder", "saber",
            "trabajo", "ciudad", "calle", "escuela", "siempre", "hoy", "bueno", "nuevo"
        )
    )

    private val frEntry = LanguageEntry(
        bcp47Code = "fr-FR",
        isoCode = "fr",
        namePtBr = "francês",
        displayNamePt = "Francês",
        nativeName = "Français",
        flagEmoji = "🇫🇷",
        speakersEstimate = "312 Milhões",
        ocrTag = "fr",
        supportsCefr = true,
        stopwords = setOf(
            "les", "des", "une", "que", "qui", "dans", "pour", "par", "avec", "sur", "pas", "plus", "est", "sont",
            "était", "etait", "être", "etre", "avoir", "mais", "cette", "cet", "ces", "tout", "tous", "toute",
            "toutes", "leur", "leurs", "nous", "vous", "ils", "elles", "elle", "mon", "ton", "son", "notre", "votre",
            "aussi", "très", "tres", "comme", "quand", "alors", "sans", "entre", "sous", "chez", "dont", "bien"
        ),
        trivialGlossWords = setOf("le", "la", "les", "un", "une", "des", "et", "ou", "mais", "de", "à", "en"),
        detectionMarkers = setOf(
            "les", "des", "dans", "pour", "avec", "une", "est", "sont", "était", "etait", "être", "etre",
            "mais", "cette", "ces", "tout", "tous", "nous", "vous", "ils", "elles", "aussi", "très", "tres",
            "comme", "quand", "alors", "sans", "entre", "chez", "dont", "qui", "que", "pas", "plus", "aux"
        ),
        detectionStrongMarkers = setOf("les", "des", "dans", "avec", "très", "être"),
        sampleLiteratureTitle = "Le Petit Prince - Antoine de Saint-Exupéry",
        sampleDocFileName = "Le Petit Prince - Chapitre 1.pdf",
        welcomeGreeting = "Bonjour ! Je suis ton tuteur LexiCage. De quoi aimerais-tu parler aujourd'hui ?",
        sampleWritingText = "Aujourd'hui je vais à l'école très vite parce que j'ai oublié le livre sur la table de ma maison.",
        ttsTestPhrase = "Bonjour ! Ceci est un test du moteur vocal hybride de LexiCage AI.",
        tutorLanguageDirective = "Conduza a prática no idioma francês (fr-FR). Responda sempre em francês natural adequado ao nível do aluno.",
        audioHints = Triple(
            "Voici deux mots de votre objectif : '%1\$s' et '%2\$s'. Essayez de faire une phrase avec l'un d'eux.",
            "Essayez d'utiliser le mot '%1\$s' dans votre prochaine réponse.",
            "Vous avez déjà pratiqué tous les mots d'aujourd'hui ! Excellent travail."
        ),
        essentialTetrisWords = listOf(
            "bonjour", "merci", "maison", "livre", "temps", "ami", "eau", "pain",
            "jour", "nuit", "parler", "aller", "faire", "vouloir", "pouvoir", "savoir",
            "travail", "ville", "rue", "école", "toujours", "aujourd'hui", "bien", "monde"
        )
    )

    private val deEntry = LanguageEntry(
        bcp47Code = "de-DE",
        isoCode = "de",
        namePtBr = "alemão",
        displayNamePt = "Alemão",
        nativeName = "Deutsch",
        flagEmoji = "🇩🇪",
        speakersEstimate = "134 Milhões",
        ocrTag = "de",
        supportsCefr = true,
        stopwords = setOf(
            "der", "die", "das", "und", "ein", "eine", "einer", "eines", "einem", "einen", "ist", "sind", "war",
            "waren", "nicht", "mit", "auf", "für", "fur", "von", "aus", "bei", "nach", "über", "uber", "unter",
            "aber", "oder", "wenn", "weil", "dass", "als", "wie", "auch", "noch", "nur", "sehr", "mehr", "wir",
            "ihr", "sie", "ich", "man", "hat", "haben", "wird", "werden", "kann", "können", "dieser", "diese", "dieses"
        ),
        trivialGlossWords = setOf("der", "die", "das", "ein", "eine", "und", "oder", "aber", "in", "auf", "mit", "zu"),
        detectionMarkers = setOf(
            "der", "die", "das", "und", "ein", "eine", "einer", "eines", "einem", "einen", "ist", "sind",
            "nicht", "mit", "auf", "für", "fur", "von", "aus", "bei", "nach", "über", "uber", "unter",
            "aber", "oder", "wenn", "weil", "dass", "als", "auch", "noch", "nur", "sehr", "mehr", "wir", "ich"
        ),
        detectionStrongMarkers = setOf("der", "die", "das", "und", "nicht", "für"),
        sampleLiteratureTitle = "Die Verwandlung - Franz Kafka",
        sampleDocFileName = "Die Verwandlung - Kapitel 1.pdf",
        welcomeGreeting = "Guten Tag! Ich bin dein LexiCage-Tutor. Worüber möchtest du heute sprechen?",
        sampleWritingText = "Heute gehe ich mit großer Eile zur Schule, weil ich das Buch auf dem Tisch meines Hauses vergessen habe.",
        ttsTestPhrase = "Hallo! Dies ist ein Test der hybriden Sprachausgabe von LexiCage AI.",
        tutorLanguageDirective = "Conduza a prática no idioma alemão (de-DE). Responda sempre em alemão natural adequado ao nível do aluno.",
        audioHints = Triple(
            "Hier sind zwei Zielwörter: '%1\$s' und '%2\$s'. Versuche, einen Satz mit einem davon zu bilden.",
            "Versuche, das Wort '%1\$s' in deiner nächsten Antwort zu verwenden.",
            "Du hast heute schon alle Zielwörter geübt! Hervorragende Arbeit."
        ),
        essentialTetrisWords = listOf(
            "hallo", "danke", "haus", "buch", "zeit", "freund", "wasser", "brot",
            "tag", "nacht", "sprechen", "gehen", "machen", "wollen", "können", "wissen",
            "arbeit", "stadt", "straße", "schule", "immer", "heute", "gut", "welt"
        )
    )

    private val jaEntry = LanguageEntry(
        bcp47Code = "ja-JP",
        isoCode = "ja",
        namePtBr = "japonês",
        displayNamePt = "Japonês",
        nativeName = "日本語",
        flagEmoji = "🇯🇵",
        speakersEstimate = "125 Milhões",
        ocrTag = "ja",
        supportsCefr = false,
        stopwords = emptySet(),
        trivialGlossWords = emptySet(),
        sampleLiteratureTitle = "こころ (Kokoro) - Natsume Sōseki",
        sampleDocFileName = "こころ (Kokoro) - 夏目漱石.pdf",
        welcomeGreeting = "こんにちは！私はあなたの LexiCage チューターです。今日は何について話しましょうか？",
        sampleWritingText = "今日は家のテーブルの上に本を忘れたので、とても急いで学校に行きます。",
        ttsTestPhrase = "こんにちは。これはLexiCage AIのハイブリッド音声テストです。",
        tutorLanguageDirective = "Conduza a prática em japonês (ja-JP). Responda sempre em japonês natural adequado ao nível do aluno.",
        audioHints = Triple(
            "今日の目標単語は「%1\$s」と「%2\$s」です。どちらかを使って文を作ってみましょう。",
            "次の返答で「%1\$s」という言葉を使ってみましょう。",
            "今日の目標単語はすべて練習しました！素晴らしいです。"
        ),
        essentialTetrisWords = listOf(
            "こんにちは", "ありがとう", "家", "本", "時間", "友達", "水", "パン",
            "今日", "夜", "話す", "行く", "する", "見る", "知る", "食べる",
            "仕事", "街", "道", "学校", "いつも", "新しい", "良い", "世界"
        )
    )

    private val itEntry = LanguageEntry(
        bcp47Code = "it-IT",
        isoCode = "it",
        namePtBr = "italiano",
        displayNamePt = "Italiano",
        nativeName = "Italiano",
        flagEmoji = "🇮🇹",
        speakersEstimate = "85 Milhões",
        ocrTag = "it",
        recommendedPiperSpecId = "piper_it_it_paola",
        supportsCefr = true,
        stopwords = setOf(
            "del", "della", "delle", "dello", "degli", "dei", "dal", "dalla", "dalle", "dallo", "dagli", "dai",
            "nel", "nella", "nelle", "nello", "negli", "nei", "sul", "sulla", "sulle", "sullo", "sugli", "sui",
            "col", "coi", "con", "per", "tra", "fra", "che", "chi", "cui", "non", "una", "uno", "gli", "alla",
            "alle", "allo", "agli", "era", "erano", "sono", "siamo", "siete", "fosse", "stato", "stata", "stati",
            "state", "come", "più", "piu", "anche", "ancora", "dopo", "prima", "sempre", "mentre", "quando",
            "dove", "perché", "perche", "quindi", "però", "pero", "oppure", "senza", "verso", "sopra", "sotto",
            "dentro", "fuori", "questo", "questa", "questi", "queste", "quello", "quella", "quelli", "quelle",
            "tutto", "tutta", "tutti", "tutte", "molto", "molta", "molti", "molte", "poco", "poca", "pochi",
            "loro", "suo", "sua", "suoi", "sue", "mio", "mia", "miei", "mie", "tuo", "tua", "tuoi", "tue",
            "nostro", "nostra", "vostro", "vostra", "solo", "così", "cosi", "già", "gia", "mai", "poi", "qui",
            "qua", "ora", "allora", "inoltre", "tuttavia", "infatti", "ogni", "altro", "altra", "altri", "altre",
            "stesso", "stessa", "aveva", "avevano", "hanno", "abbiamo", "avete", "essere", "avere"
        ),
        trivialGlossWords = setOf(
            "il", "lo", "la", "i", "gli", "le", "un", "uno", "una",
            "io", "tu", "lui", "lei", "noi", "voi", "loro",
            "e", "ed", "o", "ma", "di", "a", "da", "in", "con", "su", "per", "tra", "fra", "che", "non", "è", "ho", "ha"
        ),
        detectionMarkers = setOf(
            "che", "non", "per", "sono", "siamo", "siete", "questo", "questa", "questi", "queste",
            "quello", "quella", "perché", "perche", "più", "piu", "anche", "ancora", "sempre",
            "dalla", "della", "nella", "sulla", "alla", "degli", "delle", "dello", "nel", "sul",
            "il", "lo", "gli", "una", "uno", "con", "tra", "fra", "come", "dove", "quando", "aveva"
        ),
        detectionStrongMarkers = setOf("che", "perché", "più", "gli", "questo", "quello", "della", "il"),
        elisionPrefixPattern = Regex(
            """^(?:dell|nell|all|dall|sull|quest|quell|anch|un|d|l|c|m|t|s|v|gl)['’](.+)$""",
            RegexOption.IGNORE_CASE
        ),
        morphologyForms = mapOf(
            "vado" to "andare", "vai" to "andare", "va" to "andare", "andiamo" to "andare",
            "andate" to "andare", "vanno" to "andare", "andava" to "andare", "andavano" to "andare",
            "andò" to "andare", "andato" to "andare", "andata" to "andare", "andati" to "andare",
            "andrò" to "andare", "andrà" to "andare",
            "vedo" to "vedere", "vedi" to "vedere", "vede" to "vedere", "vediamo" to "vedere",
            "vedete" to "vedere", "vedono" to "vedere", "vedeva" to "vedere", "vedevano" to "vedere",
            "vide" to "vedere", "visto" to "vedere", "vista" to "vedere", "visti" to "vedere", "viste" to "vedere",
            "vedrò" to "vedere", "vedrà" to "vedere",
            "faccio" to "fare", "fai" to "fare", "fa" to "fare", "facciamo" to "fare",
            "fate" to "fare", "fanno" to "fare", "faceva" to "fare", "facevano" to "fare",
            "fece" to "fare", "fatto" to "fare", "fatta" to "fare", "fatti" to "fare", "fatte" to "fare",
            "farò" to "fare", "farà" to "fare", "faremo" to "fare",
            "so" to "sapere", "sai" to "sapere", "sa" to "sapere", "sappiamo" to "sapere",
            "sapete" to "sapere", "sanno" to "sapere", "sapeva" to "sapere", "sapevano" to "sapere",
            "seppe" to "sapere", "saputo" to "sapere",
            "vengo" to "venire", "vieni" to "venire", "viene" to "venire", "veniamo" to "venire",
            "venite" to "venire", "vengono" to "venire", "veniva" to "venire", "venivano" to "venire",
            "venne" to "venire", "venuto" to "venire", "venuta" to "venire", "venuti" to "venire", "venute" to "venire",
            "parlo" to "parlare", "parli" to "parlare", "parla" to "parlare", "parliamo" to "parlare",
            "parlate" to "parlare", "parlano" to "parlare", "parlava" to "parlare", "parlavano" to "parlare",
            "parlò" to "parlare", "parlato" to "parlare",
            "trovo" to "trovare", "trovi" to "trovare", "trova" to "trovare", "troviamo" to "trovare",
            "trovate" to "trovare", "trovano" to "trovare", "trovava" to "trovare", "trovavano" to "trovare",
            "trovò" to "trovare", "trovato" to "trovare", "trovata" to "trovare",
            "dico" to "dire", "dici" to "dire", "dice" to "dire", "diciamo" to "dire",
            "dite" to "dire", "dicono" to "dire", "diceva" to "dire", "disse" to "dire", "detto" to "dire",
            "uomini" to "uomo", "mani" to "mano", "occhi" to "occhio", "giorni" to "giorno",
            "case" to "casa", "cose" to "cosa", "parole" to "parola", "tempi" to "tempo",
            "cespugli" to "cespuglio", "saloni" to "salone", "libri" to "libro"
        ),
        frequencyRank = mapOf(
            "andare" to 95, "vedere" to 92, "fare" to 96, "sapere" to 89, "dire" to 94,
            "parlare" to 86, "trovare" to 83, "venire" to 90, "tempo" to 88, "giorno" to 85,
            "casa" to 87, "cosa" to 91, "uomo" to 84, "vita" to 82, "occhio" to 80,
            "mano" to 81, "parola" to 78, "mondo" to 79, "libro" to 86, "scuola" to 85,
            "acqua" to 88, "pane" to 86, "strada" to 82, "città" to 84, "amico" to 85,
            "lavoro" to 83, "sera" to 78, "mattina" to 79, "notte" to 81, "cuore" to 76,
            "faccia" to 74, "vento" to 73, "sapore" to 68, "biblioteca" to 71, "silenzio" to 66,
            "buon giorno" to 93, "grazie" to 95, "per favore" to 90,
            "fianco" to 42, "salone" to 38, "odore" to 45, "vedova" to 44, "parlamento" to 52,
            "crepuscolo" to 28, "cespuglio" to 22, "arbusto" to 19, "ghirlanda" to 18, "astrolabio" to 11
        ),
        localDictionaryPt = mapOf(
            "andare" to "ir, caminhar", "vedere" to "ver, avistar", "fare" to "fazer",
            "sapere" to "saber, conhecer", "dire" to "dizer", "parlare" to "falar, conversar",
            "trovare" to "encontrar, achar", "venire" to "vir", "tempo" to "tempo, época",
            "giorno" to "dia", "casa" to "casa, lar", "cosa" to "coisa", "uomo" to "homem",
            "vita" to "vida", "occhio" to "olho", "mano" to "mão", "parola" to "palavra",
            "mondo" to "mundo", "libro" to "livro", "scuola" to "escola", "acqua" to "água",
            "pane" to "pão", "strada" to "rua, estrada", "città" to "cidade", "amico" to "amigo",
            "lavoro" to "trabalho", "sera" to "noite, entardecer", "mattina" to "manhã",
            "notte" to "noite", "cuore" to "coração", "faccia" to "rosto, face", "vento" to "vento",
            "sapore" to "sabor, gosto", "biblioteca" to "biblioteca", "silenzio" to "silêncio",
            "buon giorno" to "bom dia", "grazie" to "obrigado", "per favore" to "por favor",
            "cespuglio" to "arbusto, moita", "arbusto" to "arbusto lenhoso",
            "astrolabio" to "astrolábio antigo", "crepuscolo" to "crepúsculo, entardecer",
            "ghirlanda" to "grinalda de flores", "fianco" to "lado, flanco", "salone" to "salão nobre",
            "odore" to "aroma, cheiro", "vedova" to "viúva", "parlamento" to "parlamento"
        ),
        spellingRules = listOf(
            CatalogSpellingRule(
                pattern = Regex("\\b[Oo]\\s+([a-zA-Z]+[at][oie])\\b"),
                originalSnippetExtractor = { it.value },
                correctedReplacement = { "ho ${it.groupValues[1]}" },
                explanationPt = "O verbo auxiliar 'avere' no presente exige 'h' inicial (ho, hai, ha, hanno) antes do particípio passado."
            ),
            CatalogSpellingRule(
                pattern = Regex("\\b[Pp]erch[èe]\\b"),
                originalSnippetExtractor = { it.value },
                correctedReplacement = { m -> if (m.value.first().isUpperCase()) "Perché" else "perché" },
                explanationPt = "A conjunção causal escreve-se com acento agudo fechado ('perché')."
            ),
            CatalogSpellingRule(
                pattern = Regex("\\bdaccordo\\b", RegexOption.IGNORE_CASE),
                originalSnippetExtractor = { it.value },
                correctedReplacement = { "d'accordo" },
                explanationPt = "A locução prepositiva exige apóstrofo obrigatório indicando a elisão da preposição 'di'."
            )
        ),
        sampleLiteratureTitle = "Il Gattopardo - Giuseppe Tomasi di Lampedusa",
        sampleDocFileName = "Il Gattopardo - Cap. 1.pdf",
        welcomeGreeting = "Buon giorno! Sono il tuo tutor LexiCage. Di cosa vorresti parlare oggi?",
        sampleWritingText = "Oggi vado a scuola con molta fretta perché ho dimenticato il libro sul tavolo della mia casa.",
        ttsTestPhrase = "Ciao! Questa è una prova del motore vocale ibrido di LexiCage AI.",
        tutorLanguageDirective = "Conduza a prática no idioma italiano (it-IT). Responda sempre em italiano natural adequado ao nível do aluno.",
        audioHints = Triple(
            "Ecco due parole della meta: '%1\$s' e '%2\$s'. Prova a formulare una frase con una di loro.",
            "Prova a utilizzare la parola '%1\$s' nella tua prossima risposta.",
            "Hai già praticato tutte le parole di oggi! Ottimo lavoro."
        ),
        essentialTetrisWords = listOf(
            "ciao", "grazie", "casa", "libro", "tempo", "amico", "acqua", "pane",
            "giorno", "notte", "parlare", "andare", "fare", "volere", "potere", "sapere",
            "lavoro", "città", "strada", "scuola", "sempre", "oggi", "molto", "nuovo"
        ),
        curatedArticles = listOf(
            CatalogArticleSample(
                "art_sicilia",
                "I Giardini Segreti della Sicilia Barocca",
                "B1 • Cultura",
                "Literatura & História",
                "Nel cuore della Sicilia, la grande casa custodiva un giardino antico dove il tempo sembrava fermarsi. Ogni giorno, all'ora del crepuscolo, l'odore intenso dei fiori e di ogni cespuglio saliva verso il salone illuminato. Chi andava lungo i sentieri di pietra poteva vedere le colline lontane e parlare in silenzio con la storia."
            ),
            CatalogArticleSample(
                "art_caffe",
                "L'Arte dell'Espresso e la Conversazione Mattutina",
                "A2 • Cotidiano",
                "Estilo de Vida",
                "Dire buon giorno al bar sotto casa è un piccolo rituale quotidiano in tutta Italia. Prima di andare a scuola o al lavoro, molte persone amano trovare un momento di calma per parlare del tempo, leggere un libro sul tavolo e sapere le ultime notizie della città."
            ),
            CatalogArticleSample(
                "art_scienza",
                "Dall'Astrolabio ai Telescopi Moderni",
                "B2 • Ciência",
                "Astronomia",
                "Secoli fa, gli studiosi osservavano il cielo notturno con un antico astrolabio di rame per misurare il tempo e la posizione delle stelle. Oggi sappiamo molto di più sull'universo, ma il desiderio dell'uomo di vedere oltre l'orizzonte e trovare nuove risposte rimane identico."
            )
        ),
        curatedLyrics = listOf(
            CatalogLyricSample(
                "lyric_notte_siciliana",
                "Canto del Crepuscolo a San Lorenzo",
                "Monólogo Lírico • Andante (JSON Timed Audio)",
                listOf(
                    CatalogLyricToken("Quando", 0.5, false),
                    CatalogLyricToken("scende", 1.2, false),
                    CatalogLyricToken("il", 1.8, false),
                    CatalogLyricToken("crepuscolo", 2.4, true),
                    CatalogLyricToken("sulla", 3.3, false),
                    CatalogLyricToken("grande", 4.0, false),
                    CatalogLyricToken("casa,", 4.7, true),
                    CatalogLyricToken("possiamo", 5.6, false),
                    CatalogLyricToken("vedere", 6.4, true),
                    CatalogLyricToken("il", 7.1, false),
                    CatalogLyricToken("tempo", 7.7, true),
                    CatalogLyricToken("passare", 8.5, false),
                    CatalogLyricToken("tra", 9.2, false),
                    CatalogLyricToken("ogni", 9.8, false),
                    CatalogLyricToken("cespuglio", 10.6, true),
                    CatalogLyricToken("del", 11.4, false),
                    CatalogLyricToken("giardino.", 12.1, false)
                )
            ),
            CatalogLyricSample(
                "lyric_mattina_firenze",
                "Buon Giorno tra i Libri",
                "Canção Acústica • Allegretto",
                listOf(
                    CatalogLyricToken("Dico", 0.4, false),
                    CatalogLyricToken("buon giorno", 1.1, true),
                    CatalogLyricToken("prima", 2.0, false),
                    CatalogLyricToken("di", 2.5, false),
                    CatalogLyricToken("andare", 3.2, true),
                    CatalogLyricToken("nel", 3.9, false),
                    CatalogLyricToken("salone", 4.6, true),
                    CatalogLyricToken("per", 5.3, false),
                    CatalogLyricToken("parlare", 6.0, true),
                    CatalogLyricToken("e", 6.6, false),
                    CatalogLyricToken("sapere", 7.3, true),
                    CatalogLyricToken("la", 8.0, false),
                    CatalogLyricToken("verità.", 8.7, false)
                )
            )
        ),
        socraticScenarios = listOf(
            CatalogSocraticScenario(
                "scen_firenze",
                "Café Literário em Florença",
                "Caffè Letterario a Firenze",
                "Prof. Lorenzo (Filólogo)",
                "Buon giorno! Vedo che sei arrivato presto nella nostra casa letteraria. Di quale libro o tempo antico vorresti parlare oggi?",
                "Bom dia! Vejo que você chegou cedo à nossa casa literária. Sobre qual livro ou tempo antigo gostaria de falar hoje?"
            ),
            CatalogSocraticScenario(
                "scen_palermo",
                "Observatório do Príncipe em Palermo",
                "Osservatorio del Principe a Palermo",
                "Don Fabrizio",
                "Al crepuscolo saliamo sempre nel salone per osservare il cielo con l'astrolabio. Che cosa riesci a vedere dalla finestra?",
                "Ao crepúsculo subimos sempre ao salão para observar o céu com o astrolábio. O que você consegue ver da janela?"
            )
        ),
        shadowingDrills = listOf(
            CatalogShadowingDrill(
                "drill_gem_1",
                "Geminação Consonantal: Casa vs. Cassa",
                "ca·sa [ˈkaːza] ≠ cas·sa [ˈkassa]",
                "Alongue a vogal 'a' em 'casa' e mantenha o 's' simples; em 'cassa', segure a consoante dupla por 1.5x.",
                "La grande casa di San Lorenzo custodiva secoli di storia.",
                "casa"
            ),
            CatalogShadowingDrill(
                "drill_gem_2",
                "Ritmo & Entonação: Fato vs. Fatto",
                "fa·to (destino) ≠ fat·to (feito)",
                "Pause brevemente no 'tt' duplo antes de liberar a oclusiva dental.",
                "Don Fabrizio andava avanti e indietro lungo la biblioteca.",
                "andare"
            ),
            CatalogShadowingDrill(
                "drill_gem_3",
                "Prosódia Palatal: Figlio & Cespuglio",
                "gli [ʎː] • sc [ʃː]",
                "Encoste o dorso da língua no palato duro para produzir o som lateral palatal 'gli'.",
                "L'odore di rosmarino saliva secco da ogni cespuglio del giardino.",
                "cespuglio"
            )
        ),
        imitazioneDrills = listOf(
            CatalogImitazioneDrill(
                id = "imi_1",
                targetSentence = "Buon giorno! Oggi voglio parlare del tempo e della nostra grande casa.",
                ipa = "/bwɔn ˈdʒorno ˈɔddʒi ˈvɔʎʎo parˈlare del ˈtempo e della ˈnɔstra ˈɡrande ˈkaza/",
                translationPt = "Bom dia! Hoje quero falar do tempo e da nossa grande casa.",
                contextInfo = "B1 • Entonação Aberta & Líquida Palatal",
                xpReward = 25,
                audioDurationSec = 4.2f
            ),
            CatalogImitazioneDrill(
                id = "imi_2",
                targetSentence = "All'ora del crepuscolo il profumo di rosmarino saliva da ogni cespuglio.",
                ipa = "/alˈlora del kreˈpuskolo il proˈfumo di rozmaˈrino saˈliva da ˈoɲɲi tʃesˈpuʎʎo/",
                translationPt = "Na hora do crepúsculo, o aroma de alecrim subia de cada arbusto.",
                contextInfo = "B2 • Prosa Clássica",
                xpReward = 35,
                audioDurationSec = 4.8f
            ),
            CatalogImitazioneDrill(
                id = "imi_3",
                targetSentence = "Non dobbiamo avere fretta quando cerchiamo la verità nei libri antichi.",
                ipa = "/non dobˈbjamo aˈvere ˈfretta ˈkwando tʃerˈkjamo la veriˈta nei ˈlibri anˈtiki/",
                translationPt = "Não devemos ter pressa quando buscamos a verdade nos livros antigos.",
                contextInfo = "B2 • Geminação Consonantal (bb / tt)",
                xpReward = 30,
                audioDurationSec = 4.5f
            )
        )
    )

    private val ptStudyEntry = LanguageEntry(
        bcp47Code = "pt-PT",
        isoCode = "pt",
        namePtBr = "português europeu",
        displayNamePt = "Português (Portugal)",
        nativeName = "Português",
        flagEmoji = "🇵🇹",
        speakersEstimate = "264 Milhões",
        ocrTag = "pt-BR",
        supportsCefr = true,
        stopwords = setOf(
            "que", "não", "nao", "uma", "uns", "umas", "com", "para", "por", "como", "mais", "mas", "foi", "são",
            "sao", "dos", "das", "nos", "nas", "ele", "ela", "eles", "elas", "isso", "esse", "essa", "este",
            "esta", "isto", "seu", "sua", "seus", "suas", "tem", "ser", "está", "esta", "estão", "estao", "era",
            "eram", "muito", "muita", "muitos", "muitas", "também", "tambem", "pelo", "pela", "pelos", "pelas",
            "entre", "sobre", "sem", "quando", "onde", "porque", "porquê", "então", "entao", "ainda", "agora",
            "depois", "antes", "mesmo", "mesma", "todo", "toda", "todos", "todas", "outro", "outra", "outros",
            "outras", "você", "voce", "vocês", "voces", "meu", "minha", "nosso", "nossa", "ter", "havia", "foram"
        ),
        trivialGlossWords = setOf("o", "a", "os", "as", "um", "uma", "e", "ou", "mas", "de", "em", "para", "com"),
        detectionMarkers = setOf(
            "não", "nao", "são", "sao", "você", "voce", "vocês", "voces", "também", "tambem",
            "muito", "muita", "muitos", "muitas", "pelo", "pela", "pelos", "pelas", "com",
            "uma", "uns", "umas", "para", "dos", "das", "nos", "nas", "isso", "isto",
            "então", "entao", "ainda", "sempre", "quando", "onde", "porque", "sobre", "entre",
            "foi", "foram", "era", "está", "estão", "meu", "minha", "nosso", "nossa", "já", "até"
        ),
        detectionStrongMarkers = setOf("não", "são", "você", "também", "pelo", "pela"),
        sampleLiteratureTitle = "Os Maias - Eça de Queirós",
        sampleDocFileName = "Os Maias - Cap. 1.pdf",
        welcomeGreeting = "Olá! Sou o teu tutor LexiCage. Sobre o que gostarias de conversar hoje?",
        sampleWritingText = "Hoje vou para a escola com muita pressa porque me esqueci do livro em cima da mesa de casa.",
        ttsTestPhrase = "Olá! Esta é uma prova rápida do motor híbrido de voz do LexiCage AI.",
        tutorLanguageDirective = "Conduza a prática em português europeu (pt-PT).",
        audioHints = Triple(
            "Aqui estão duas palavras da meta: '%1\$s' e '%2\$s'. Tenta formular uma frase com uma delas.",
            "Tenta usar a palavra '%1\$s' na tua próxima resposta.",
            "Já praticaste todas as palavras de hoje! Excelente trabalho."
        ),
        essentialTetrisWords = listOf(
            "olá", "obrigado", "casa", "livro", "tempo", "amigo", "água", "pão",
            "dia", "noite", "falar", "ir", "fazer", "querer", "poder", "saber",
            "trabalho", "cidade", "rua", "escola", "sempre", "hoje", "bom", "mundo"
        )
    )

    private val ruEntry = LanguageEntry(
        bcp47Code = "ru-RU",
        isoCode = "ru",
        namePtBr = "russo",
        displayNamePt = "Russo",
        nativeName = "Русский",
        flagEmoji = "🇷🇺",
        speakersEstimate = "255 Milhões",
        ocrTag = "ru",
        supportsCefr = true,
        supportsConjugationTable = true,
        stopwords = setOf(
            "и", "в", "во", "не", "что", "он", "на", "я", "с", "со", "как", "а", "то", "все", "она",
            "так", "его", "но", "да", "ты", "к", "у", "же", "вы", "за", "бы", "по", "только", "ее",
            "мне", "было", "вот", "от", "меня", "еще", "нет", "о", "из", "ему", "теперь", "когда",
            "даже", "ну", "вдруг", "ли", "если", "уже", "или", "ни", "быть", "был", "него", "до"
        ),
        trivialGlossWords = setOf("и", "в", "на", "не", "с", "к", "у", "о", "а", "но"),
        sampleLiteratureTitle = "Преступление и наказание - Фёдор Достоевский",
        sampleDocFileName = "Crime e Castigo - Cap. 1.pdf",
        welcomeGreeting = "Здравствуйте! Я ваш репетитор LexiCage. О чём вы хотели бы поговорить сегодня?",
        sampleWritingText = "Сегодня я очень спешу в школу, потому что забыл книгу на столе у себя дома.",
        ttsTestPhrase = "Здравствуйте! Это быстрая проверка гибридного голосового движка LexiCage AI.",
        tutorLanguageDirective = "Ведите диалог и учебную практику исключительно на русском языке (ru-RU). Не меняйте язык сессии при разовых запросах перевода.",
        audioHints = Triple(
            "Вот два целевых слова: '%1\$s' и '%2\$s'. Попробуйте составить предложение с одним из них.",
            "Попробуйте использовать слово '%1\$s' в следующем ответе.",
            "Вы уже отработали все целевые слова на сегодня! Отличная работа."
        ),
        essentialTetrisWords = listOf(
            "привет", "спасибо", "дом", "книга", "время", "друг", "вода", "хлеб",
            "день", "ночь", "говорить", "идти", "делать", "хотеть", "мочь", "знать",
            "работа", "город", "улица", "школа", "всегда", "сегодня", "новый", "мир"
        )
    )

    private val zhEntry = LanguageEntry(
        bcp47Code = "zh-CN",
        isoCode = "zh",
        namePtBr = "chinês (mandarim)",
        displayNamePt = "Chinês (Mandarim)",
        nativeName = "中文",
        flagEmoji = "🇨🇳",
        speakersEstimate = "1.1 Bilhões",
        ocrTag = "zh-Hani-CN",
        supportsCefr = false,
        supportsConjugationTable = false,
        stopwords = emptySet(),
        trivialGlossWords = emptySet(),
        sampleLiteratureTitle = "呐喊 (Nàhǎn) - 鲁迅 (Lu Xun)",
        sampleDocFileName = "Nàhǎn - Lu Xun.pdf",
        welcomeGreeting = "你好！我是你的 LexiCage 语言导师。今天你想聊些什么？",
        sampleWritingText = "今天我匆忙去学校，因为我把书忘在家里的桌子上了。",
        ttsTestPhrase = "你好！这是 LexiCage AI 混合语音引擎的快速测试。",
        tutorLanguageDirective = "请全程使用简体中文（普通话 zh-CN）进行对话与学习练习。即使学生临时请求翻译，也不要永久切换会话语言。",
        audioHints = Triple(
            "这里有两个目标词汇：“%1\$s”和“%2\$s”。请尝试用其中一个造句。",
            "请在下一句回答中尝试使用“%1\$s”。",
            "你今天已经练习了所有目标词汇！做得好。"
        ),
        essentialTetrisWords = listOf(
            "你好", "谢谢", "家", "书", "时间", "朋友", "水", "面包",
            "今天", "晚上", "说", "去", "做", "想", "会", "知道",
            "工作", "城市", "路", "学校", "总是", "吃", "好", "世界"
        )
    )

    private val nbEntry = LanguageEntry(
        bcp47Code = "nb-NO",
        isoCode = "nb",
        namePtBr = "norueguês (bokmål)",
        displayNamePt = "Norueguês",
        nativeName = "Norsk (Bokmål)",
        flagEmoji = "🇳🇴",
        speakersEstimate = "5.5 Milhões",
        ocrTag = "no",
        supportsCefr = true,
        supportsConjugationTable = true,
        stopwords = setOf(
            "og", "i", "jeg", "det", "at", "en", "et", "den", "til", "er", "som", "på", "de", "med",
            "han", "av", "ikke", "ikkje", "der", "så", "var", "meg", "seg", "men", "ett", "har", "om",
            "vi", "min", "mitt", "ha", "hadde", "hun", "nå", "over", "da", "ved", "fra", "du", "ut",
            "sin", "dem", "oss", "opp", "man", "kan", "hans", "hvor", "eller", "hva", "skal", "selv"
        ),
        trivialGlossWords = setOf("og", "i", "en", "et", "er", "det", "på", "til", "av"),
        detectionMarkers = setOf("og", "jeg", "det", "ikke", "på", "med", "som", "til", "fra", "jeg", "vær", "skal"),
        detectionStrongMarkers = setOf("ikke", "på", "jeg", "og", "vær"),
        sampleLiteratureTitle = "Sult - Knut Hamsun",
        sampleDocFileName = "Sult - Knut Hamsun.pdf",
        welcomeGreeting = "Hei! Jeg er din LexiCage-lærer. Hva har du lyst til å snakke om i dag?",
        sampleWritingText = "I dag går jeg raskt til skolen fordi jeg glemte boken på bordet hjemme hos meg.",
        ttsTestPhrase = "Hei! Dette er en rask test av LexiCage AI sin hybride talemotor.",
        tutorLanguageDirective = "Gjennomfør samtalen og språktreningen utelukkende på norsk bokmål (nb-NO). Ikke bytt øktens språk hvis eleven ber om en kort oversettelse.",
        audioHints = Triple(
            "Her er to målord: '%1\$s' og '%2\$s'. Prøv å lage en setning med ett av dem.",
            "Prøv å bruke ordet '%1\$s' i ditt neste svar.",
            "Du har allerede øvd på alle målordene for i dag! Kjempebra."
        ),
        essentialTetrisWords = listOf(
            "hei", "takk", "hus", "bok", "tid", "venn", "vann", "brød",
            "dag", "natt", "snakke", "gå", "gjøre", "ville", "kunne", "vite",
            "arbeid", "by", "gate", "skole", "alltid", "i dag", "god", "verden"
        )
    )

    private val thEntry = LanguageEntry(
        bcp47Code = "th-TH",
        isoCode = "th",
        namePtBr = "tailandês",
        displayNamePt = "Tailandês",
        nativeName = "ไทย",
        flagEmoji = "🇹🇭",
        speakersEstimate = "60 Milhões",
        ocrTag = "th",
        supportsCefr = false,
        supportsConjugationTable = false,
        stopwords = emptySet(),
        trivialGlossWords = emptySet(),
        sampleLiteratureTitle = "สี่แผ่นดิน (Si Phaendin) - คึกฤทธิ์ ปราโมช",
        sampleDocFileName = "Si Phaendin - Cap. 1.pdf",
        welcomeGreeting = "สวัสดีครับ/ค่ะ! ฉันคือติวเตอร์ LexiCage ของคุณ วันนี้อยากคุยเรื่องอะไรดีครับ/คะ?",
        sampleWritingText = "วันนี้ฉันรีบไปโรงเรียนมากเพราะลืมหนังสือไว้บนโต๊ะที่บ้าน",
        ttsTestPhrase = "สวัสดีครับ นี่คือการทดสอบระบบเสียงไฮบริดของ LexiCage AI",
        tutorLanguageDirective = "สนทนาและฝึกภาษาไทย (th-TH) เป็นหลักตลอดทั้งเซสชัน อย่าเปลี่ยนภาษาหลักของห้องเรียนแม้ผู้เรียนจะขอคำแปลเฉพาะจุด",
        audioHints = Triple(
            "นี่คือคำเป้าหมายสองคำ: '%1\$s' และ '%2\$s' ลองแต่งประโยคด้วยคำใดคำหนึ่ง",
            "ลองใช้คำว่า '%1\$s' ในคำตอบถัดไปของคุณ",
            "คุณได้ฝึกคำเป้าหมายทั้งหมดสำหรับวันนี้แล้ว เยี่ยมมาก!"
        ),
        essentialTetrisWords = listOf(
            "สวัสดี", "ขอบคุณ", "บ้าน", "หนังสือ", "เวลา", "เพื่อน", "น้ำ", "ขนมปัง",
            "วัน", "คืน", "พูด", "ไป", "ทำ", "อยาก", "รู้", "กิน",
            "งาน", "เมือง", "ถนน", "โรงเรียน", "เสมอ", "วันนี้", "ดี", "โลก"
        )
    )

    val genericTetrisFallbackWords: List<String> = listOf(
        "hello", "word", "study", "practice", "speak", "read", "write", "learn",
        "book", "time", "friend", "water", "house", "day", "night", "today",
        "city", "work", "school", "good", "new", "always", "question", "answer"
    )

    /**
     * Lista ordenada de idiomas disponíveis para escolha em Ajustes (11 predefinidos).
     * Não há prioridade implícita ou idioma padrão.
     */
    val allStudyLanguages: List<LanguageEntry> = listOf(
        enEntry,
        esEntry,
        frEntry,
        deEntry,
        jaEntry,
        itEntry,
        ptStudyEntry,
        ruEntry,
        zhEntry,
        nbEntry,
        thEntry
    )

    private val entriesByBcp47: Map<String, LanguageEntry> =
        allStudyLanguages.associateBy { it.bcp47Code.lowercase(Locale.ROOT) }

    private val entriesByIso: Map<String, LanguageEntry> =
        allStudyLanguages.associateBy { it.isoCode.lowercase(Locale.ROOT) }

    private val customEntries = CopyOnWriteArrayList<LanguageEntry>()

    fun registerCustomProfiles(profiles: List<CustomLanguageProfile>) {
        customEntries.clear()
        profiles.forEach { profile ->
            val iso = profile.isoCode.trim().lowercase(Locale.ROOT)
            val bcp47 = profile.bcp47Locale.trim()
            if (iso.isBlank() || iso == "und" || bcp47.isBlank()) return@forEach
            if (iso in entriesByIso) return@forEach
            customEntries.add(
                LanguageEntry(
                    bcp47Code = bcp47,
                    isoCode = iso,
                    namePtBr = profile.displayName.lowercase(Locale.ROOT),
                    displayNamePt = profile.displayName,
                    nativeName = profile.nativeName,
                    flagEmoji = profile.flagEmoji.ifBlank { "🌐" },
                    speakersEstimate = "Customizado (BCP-47)",
                    ocrTag = profile.digitalInkTag.ifBlank { bcp47 },
                    supportsCefr = true,
                    supportsConjugationTable = profile.supportsConjugationTable,
                    sampleLiteratureTitle = "${profile.displayName} (${profile.bcp47Locale})",
                    sampleDocFileName = "${profile.displayName}.txt",
                    welcomeGreeting = "Hello! Let's practice ${profile.nativeName} (${profile.bcp47Locale}) together.",
                    sampleWritingText = profile.nativeName,
                    ttsTestPhrase = profile.nativeName,
                    tutorLanguageDirective = profile.pedagogicalDirective,
                    audioHints = Triple(
                        "Pratique estas palavras em ${profile.nativeName}: '%1\$s' e '%2\$s'.",
                        "Tente usar '%1\$s' na sua próxima resposta em ${profile.nativeName}.",
                        "Você já praticou todas as palavras em ${profile.nativeName} hoje!"
                    ),
                    essentialTetrisWords = genericTetrisFallbackWords
                )
            )
        }
    }

    fun clearCustomProfiles() {
        customEntries.clear()
    }

    fun allAvailableStudyLanguages(): List<LanguageEntry> =
        allStudyLanguages + customEntries.sortedBy { it.displayNamePt.lowercase(Locale.ROOT) }

    val allPiperSpecs: List<CatalogPiperSpecDef> = listOf(
        CatalogPiperSpecDef(
            id = "piper_pt_br_faber",
            locale = "pt-BR",
            displayName = "Piper PT-BR (Faber Medium)",
            approxSizeMb = 60,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-pt_BR-faber-medium.tar.bz2",
            modelFileName = "pt_BR-faber-medium.onnx"
        ),
        CatalogPiperSpecDef(
            id = "piper_it_it_paola",
            locale = "it-IT",
            displayName = "Piper IT-IT (Paola Medium)",
            approxSizeMb = 60,
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-it_IT-paola-medium.tar.bz2",
            modelFileName = "it_IT-paola-medium.onnx"
        )
    )

    val allOnlineVoices: List<CatalogVoiceDef> = listOf(
        CatalogVoiceDef("pt-BR-Chirp3-HD-Achernar", "Achernar (F • Chirp 3 HD)", "pt-BR", "google_cloud", true),
        CatalogVoiceDef("pt-BR-Chirp3-HD-Achird", "Achird (M • Chirp 3 HD)", "pt-BR", "google_cloud", true),
        CatalogVoiceDef("pt-BR-Chirp3-HD-Charon", "Charon (M • Chirp 3 HD)", "pt-BR", "google_cloud", true),
        CatalogVoiceDef("pt-BR-Neural2-A", "Neural2-A (F • Leve)", "pt-BR", "google_cloud", false),
        CatalogVoiceDef("pt-BR-Neural2-B", "Neural2-B (M • Leve)", "pt-BR", "google_cloud", false),
        CatalogVoiceDef("pt-BR-Neural2-C", "Neural2-C (F • Leve)", "pt-BR", "google_cloud", false),
        CatalogVoiceDef("it-IT-Chirp3-HD-Achernar", "Achernar IT (F • Chirp 3 HD)", "it-IT", "google_cloud", true),
        CatalogVoiceDef("it-IT-Chirp3-HD-Charon", "Charon IT (M • Chirp 3 HD)", "it-IT", "google_cloud", true),
        CatalogVoiceDef("it-IT-Neural2-A", "Neural2-A IT (F)", "it-IT", "google_cloud", false),
        CatalogVoiceDef("en-US-Chirp3-HD-Achernar", "Achernar EN (F • Chirp 3 HD)", "en-US", "google_cloud", true),
        CatalogVoiceDef("en-US-Neural2-F", "Neural2-F EN (F)", "en-US", "google_cloud", false),
        CatalogVoiceDef("es-ES-Chirp3-HD-Achernar", "Achernar ES (F • Chirp 3 HD)", "es-ES", "google_cloud", true),
        CatalogVoiceDef("fr-FR-Chirp3-HD-Achernar", "Achernar FR (F • Chirp 3 HD)", "fr-FR", "google_cloud", true),
        CatalogVoiceDef("de-DE-Chirp3-HD-Achernar", "Achernar DE (F • Chirp 3 HD)", "de-DE", "google_cloud", true),
        CatalogVoiceDef("ja-JP-Chirp3-HD-Achernar", "Achernar JA (F • Chirp 3 HD)", "ja-JP", "google_cloud", true),

        CatalogVoiceDef("pt-BR-FranciscaNeural", "Francisca Neural (F)", "pt-BR", "azure", false),
        CatalogVoiceDef("pt-BR-AntonioNeural", "Antonio Neural (M)", "pt-BR", "azure", false),
        CatalogVoiceDef("pt-BR-ThalitaMultilingualNeural", "Thalita Multilingual (F)", "pt-BR", "azure", false),
        CatalogVoiceDef("it-IT-ElsaNeural", "Elsa Neural (F)", "it-IT", "azure", false),
        CatalogVoiceDef("it-IT-DiegoNeural", "Diego Neural (M)", "it-IT", "azure", false),
        CatalogVoiceDef("en-US-JennyNeural", "Jenny Neural (F)", "en-US", "azure", false),
        CatalogVoiceDef("es-ES-ElviraNeural", "Elvira Neural (F)", "es-ES", "azure", false),
        CatalogVoiceDef("fr-FR-DeniseNeural", "Denise Neural (F)", "fr-FR", "azure", false),
        CatalogVoiceDef("de-DE-KatjaNeural", "Katja Neural (F)", "de-DE", "azure", false),
        CatalogVoiceDef("ja-JP-NanamiNeural", "Nanami Neural (F)", "ja-JP", "azure", false),

        CatalogVoiceDef("Kore", "Kore (Clara • Gemini)", "multi", "gemini", false),
        CatalogVoiceDef("Puck", "Puck (Expressiva • Gemini)", "multi", "gemini", false),
        CatalogVoiceDef("Fenrir", "Fenrir (Grave • Gemini)", "multi", "gemini", false)
    )

    fun normalizeIsoCode(raw: String?): String? {
        val cleaned = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (cleaned.isBlank() || cleaned == "und") return null
        val normalizedSeparators = cleaned.replace('_', '-')
        val base = normalizedSeparators.substringBefore('-')
        val customMatch = customEntries.firstOrNull {
            it.bcp47Code.equals(normalizedSeparators, ignoreCase = true) ||
                it.isoCode.equals(base, ignoreCase = true)
        }
        return when (base) {
            "it", "italian", "italiano" -> "it"
            "en", "english", "inglês", "ingles" -> "en"
            "es", "spanish", "espanhol", "español", "espanol" -> "es"
            "fr", "french", "francês", "frances", "français" -> "fr"
            "de", "german", "alemão", "alemao", "deutsch" -> "de"
            "ja", "jp", "japanese", "japonês", "japones" -> "ja"
            "pt", "portuguese", "português", "portugues" -> "pt"
            "ru", "russian", "russo", "русский" -> "ru"
            "zh", "chinese", "chinês", "chines", "mandarin", "mandarim", "中文" -> "zh"
            "nb", "no", "norwegian", "norueguês", "noruegues", "norsk", "bokmal", "bokmål" -> "nb"
            "th", "thai", "tailandês", "tailandes", "ไทย" -> "th"
            else -> when {
                base in entriesByIso -> base
                customMatch != null -> customMatch.isoCode
                else -> null
            }
        }
    }

    fun normalizeToBcp47(raw: String?): String? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isBlank()) return null
        val normalizedSeparators = cleaned.replace('_', '-')
        entriesByBcp47[normalizedSeparators.lowercase(Locale.ROOT)]?.let { return it.bcp47Code }
        customEntries.firstOrNull {
            it.bcp47Code.equals(normalizedSeparators, ignoreCase = true)
        }?.let { return it.bcp47Code }
        val iso = normalizeIsoCode(normalizedSeparators) ?: return null
        return entriesByIso[iso]?.bcp47Code
            ?: customEntries.firstOrNull { it.isoCode.equals(iso, ignoreCase = true) }?.bcp47Code
    }

    fun entryOrNull(code: String?): LanguageEntry? {
        val bcp47 = normalizeToBcp47(code) ?: return null
        return entriesByBcp47[bcp47.lowercase(Locale.ROOT)]
            ?: customEntries.firstOrNull { it.bcp47Code.equals(bcp47, ignoreCase = true) }
    }

    fun isValidTargetLanguage(code: String?): Boolean = normalizeToBcp47(code) != null

    fun guessPosFor(lemma: String, code: String?): String {
        val entry = entryOrNull(code) ?: return "Lema"
        return when (entry.isoCode) {
            "it" -> when {
                lemma.contains(" ") -> "Espressione"
                lemma.endsWith("are") || lemma.endsWith("ere") || lemma.endsWith("ire") -> "Verbo"
                lemma.endsWith("mente") -> "Avverbio"
                lemma.endsWith("o") || lemma.endsWith("a") || lemma.endsWith("e") -> "Sostantivo"
                else -> "Lema"
            }
            "es" -> when {
                lemma.contains(" ") -> "Expresión"
                lemma.endsWith("ar") || lemma.endsWith("er") || lemma.endsWith("ir") -> "Verbo"
                lemma.endsWith("mente") -> "Advérbio"
                else -> "Lema"
            }
            "fr" -> when {
                lemma.contains(" ") -> "Expression"
                lemma.endsWith("er") || lemma.endsWith("ir") || lemma.endsWith("re") -> "Verbo"
                lemma.endsWith("ment") -> "Advérbio"
                else -> "Lema"
            }
            else -> "Lema"
        }
    }

    /**
     * Score específico de idioma para detecção heurística em [LanguageDetector].
     */
    fun scoreOrthographyAndMorphology(isoCode: String, sample: String, tokens: List<String>): Float {
        var extra = 0f
        when (isoCode) {
            "es" -> {
                if (sample.contains('¿') || sample.contains('¡') || sample.contains('ñ') || sample.contains('Ñ')) extra += 6f
                for (t in tokens) {
                    if (t.endsWith("ción") || t.endsWith("ciones") || t.endsWith("ñ")) extra += 3.5f
                }
            }
            "pt" -> {
                if (sample.contains('ã') || sample.contains('õ') || sample.contains('Ã') || sample.contains('Õ')) extra += 6f
                for (t in tokens) {
                    if (t.endsWith("ção") || t.endsWith("ções") || t.endsWith("ões") || t.contains("lh") || t.contains("nh")) {
                        extra += 3.5f
                    }
                }
            }
            "de" -> {
                if (sample.contains('ß')) extra += 7f
                if (sample.contains('ä') || sample.contains('ö') || sample.contains('ü')) extra += 2.5f
                for (t in tokens) {
                    if (t.startsWith("sch") || t.endsWith("ung") || t.endsWith("keit") || t.endsWith("heit")) extra += 2.2f
                }
            }
            "fr" -> {
                if (sample.contains('œ') || sample.contains('ê') || sample.contains('î') || sample.contains('ô') || sample.contains('û')) {
                    extra += 3f
                }
                for (t in tokens) {
                    if (t.endsWith("tion") && (t.contains("é") || t.contains("è"))) extra += 2.0f
                    if (t.endsWith("eau") || t.endsWith("eaux") || t.endsWith("ment")) extra += 1.2f
                }
            }
            "it" -> {
                for (t in tokens) {
                    if (t.endsWith("zione") || t.endsWith("zioni") || t.startsWith("gli") || t.contains("gn") ||
                        t.startsWith("dell'") || t.startsWith("nell'") || t.startsWith("all'") || t.startsWith("un'")
                    ) {
                        extra += 3.0f
                    }
                }
            }
            "en" -> {
                for (t in tokens) {
                    if (t.endsWith("ing") || t.endsWith("tion") || t.startsWith("th") || t.startsWith("wh")) extra += 1.8f
                }
            }
        }
        return extra
    }

    val japaneseIsoCode: String = jaEntry.isoCode
    val chineseIsoCode: String = zhEntry.isoCode
    val thaiIsoCode: String = thEntry.isoCode
    val italianIsoCode: String = itEntry.isoCode
    val noSpaceIsoCodes: Set<String> = setOf("ja", "zh", "th", "km", "lo", "my")

    fun stopwordsFor(code: String?): Set<String> = entryOrNull(code)?.stopwords.orEmpty()

    fun trivialGlossWordsFor(code: String?): Set<String> = entryOrNull(code)?.trivialGlossWords.orEmpty()

    fun allTrivialGlossWords(): Set<String> = allStudyLanguages.flatMapTo(HashSet()) { it.trivialGlossWords }

    val extraReplyJsonKeys: List<String> = listOf("italianResponse", "italian", "risposta")

    fun nameOf(code: String?): String = entryOrNull(code)?.namePtBr ?: "idioma selecionado"

    fun displayNameOf(code: String?): String = entryOrNull(code)?.displayNamePt ?: "Não selecionado"

    fun localeOrNull(code: String?): Locale? = entryOrNull(code)?.ttsLocale

    fun ocrTagOrNull(code: String?): String? {
        val normalized = code?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (normalized == "zh" || normalized.startsWith("zh-")) return "zh-Hani-CN"
        return entryOrNull(code)?.ocrTag
    }

    fun supportedOcrIsoCodes(): Set<String> = allAvailableStudyLanguages().map { it.isoCode }.toSet()

    fun essentialTetrisWordsFor(code: String?): List<String> =
        entryOrNull(code)?.essentialTetrisWords?.takeIf { it.isNotEmpty() }
            ?: genericTetrisFallbackWords

    fun curatedArticlesFor(code: String?): List<CatalogArticleSample> =
        entryOrNull(code)?.curatedArticles.orEmpty()

    fun curatedLyricsFor(code: String?): List<CatalogLyricSample> =
        entryOrNull(code)?.curatedLyrics.orEmpty()

    fun socraticScenariosFor(code: String?): List<CatalogSocraticScenario> =
        entryOrNull(code)?.socraticScenarios.orEmpty()

    fun shadowingDrillsFor(code: String?): List<CatalogShadowingDrill> =
        entryOrNull(code)?.shadowingDrills.orEmpty()

    fun imitazioneDrillsFor(code: String?): List<CatalogImitazioneDrill> =
        entryOrNull(code)?.imitazioneDrills.orEmpty()

    fun demoSeedFor(code: String?): CatalogDemoSeed? {
        val entry = entryOrNull(code) ?: return null
        if (entry.isoCode != "it") {
            return CatalogDemoSeed(
                fileName = entry.sampleDocFileName,
                totalWords = entry.sampleWritingText.split(Regex("\\s+")).size,
                text = entry.sampleWritingText,
                lemmas = emptyList()
            )
        }
        val sampleText = """
            Don Fabrizio andava avanti e indietro lungo la biblioteca con passo pesante.
            Dalla finestra alta vedeva la collina arsa dal sole di maggio.

            Il principe parlava con voce calma ma imperiosa alla servitù.
            Padre Pirrone mormorò un devoto buon giorno entrando nella sala.

            Tutti sapevano che Tancredi era atteso per l'ora del pranzo.
            Non c'era più tempo per le vecchie cerimonie borboniche.

            La grande casa di San Lorenzo custodiva secoli di orgoglio familiare.
            L'odore di rosmarino saliva secco da ogni cespuglio del giardino roccioso.

            Sulla scrivania lucida d'ebano risaltava un pesante astrolabio di rame.
            Il crepuscolo siciliano avvolse le statue marmoree della fontana.

            Don Fabrizio trovò la pace soltanto osservando le costellazioni celesti.
            Gli specchi del gran salone riflettevano la luce calda delle candele.
        """.trimIndent()
        return CatalogDemoSeed(
            fileName = entry.sampleDocFileName,
            totalWords = 1450,
            text = sampleText,
            lemmas = listOf(
                CatalogDemoLemmaSeed(
                    "lem_1", "andare", "Verbo", "ir, caminhar, dirigir-se", 4.1, 95, 92.4, "ESSENTIAL", 1,
                    "Don Fabrizio andava avanti e indietro lungo la biblioteca con passo pesante.",
                    "Don Fabrizio [...] avanti e indietro lungo la biblioteca con passo pesante.",
                    isPastDue = true, intervalDays = 1, repetitions = 1, stability = 1.4, difficulty = 5.0,
                    variations = listOf("vado" to 5, "andiamo" to 4, "andava" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_2", "vedere", "Verbo", "ver, avistar, perceber", 3.8, 92, 88.6, "ESSENTIAL", 1,
                    "Dalla finestra alta vedeva la collina arsa dal sole di maggio.",
                    "Dalla finestra alta [...] la collina arsa dal sole di maggio.",
                    isPastDue = true, intervalDays = 1, repetitions = 1, stability = 1.4, difficulty = 5.0,
                    variations = listOf("vedeva" to 4, "visto" to 3, "vediamo" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_3", "parlare", "Verbo", "falar, conversar", 3.2, 86, 82.1, "ESSENTIAL", 0,
                    "Il principe parlava con voce calma ma imperiosa alla servitù.",
                    "Il principe [...] con voce calma ma imperiosa alla servitù.",
                    variations = listOf("parlava" to 3, "parlò" to 2, "parlato" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_4", "buon giorno", "Espressione", "bom dia (cumprimento)", 2.6, 93, 84.5, "ESSENTIAL", 0,
                    "Padre Pirrone mormorò un devoto buon giorno entrando nella sala.",
                    "Padre Pirrone mormorò un devoto [...] entrando nella sala.",
                    variations = listOf("buon giorno" to 4, "buongiorno" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_5", "sapere", "Verbo", "saber, ter conhecimento", 2.9, 89, 81.3, "ESSENTIAL", 0,
                    "Tutti sapevano che Tancredi era atteso per l'ora del pranzo.",
                    "Tutti [...] che Tancredi era atteso per l'ora del pranzo.",
                    variations = listOf("sapeva" to 4, "so" to 2, "sappiamo" to 1)
                ),
                CatalogDemoLemmaSeed(
                    "lem_6", "tempo", "Sostantivo", "tempo, época, clima", 2.4, 88, 78.2, "ESSENTIAL", 0,
                    "Non c'era più tempo per le vecchie cerimonie borboniche.",
                    "Non c'era più [...] per le vecchie cerimonie borboniche.",
                    variations = listOf("tempo" to 3, "tempi" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_7", "casa", "Sostantivo", "casa, residência nobre", 2.1, 87, 75.9, "ESSENTIAL", 2,
                    "La grande casa di San Lorenzo custodiva secoli di orgoglio familiare.",
                    "La grande [...] di San Lorenzo custodiva secoli di orgoglio familiare.",
                    intervalDays = 5, repetitions = 3, stability = 6.2, difficulty = 4.5,
                    variations = listOf("casa" to 4, "case" to 1)
                ),
                CatalogDemoLemmaSeed(
                    "lem_8", "cespuglio", "Sostantivo", "arbusto, moita, matagal", 0.8, 22, 26.4, "NICHE", 0,
                    "L'odore di rosmarino saliva secco da ogni cespuglio del giardino roccioso.",
                    "L'odore di rosmarino saliva secco da ogni [...] del giardino roccioso.",
                    variations = listOf("cespuglio" to 1, "cespugli" to 1)
                ),
                CatalogDemoLemmaSeed(
                    "lem_9", "astrolabio", "Sostantivo", "astrolábio astronômico", 0.5, 11, 15.2, "NICHE", 0,
                    "Sulla scrivania lucida d'ebano risaltava un pesante astrolabio di rame.",
                    "Sulla scrivania lucida d'ebano risaltava un pesante [...] di rame.",
                    variations = listOf("astrolabio" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_10", "crepuscolo", "Sostantivo", "crepúsculo, anoitecer suave", 0.9, 28, 32.0, "NICHE", 0,
                    "Il crepuscolo siciliano avvolse le statue marmoree della fontana.",
                    "Il [...] siciliano avvolse le statue marmoree della fontana.",
                    variations = listOf("crepuscolo" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_11", "trovare", "Verbo", "encontrar, achar", 2.0, 83, 72.8, "ESSENTIAL", 0,
                    "Don Fabrizio trovò la pace soltanto osservando le costellazioni celesti.",
                    "Don Fabrizio [...] la pace soltanto osservando le costellazioni celesti.",
                    variations = listOf("trovava" to 2, "trovato" to 2)
                ),
                CatalogDemoLemmaSeed(
                    "lem_12", "salone", "Sostantivo", "salão nobre, sala de recepção", 1.1, 38, 41.5, "NICHE", 0,
                    "Gli specchi del gran salone riflettevano la luce calda delle candele.",
                    "Gli specchi del gran [...] riflettevano la luce calda delle candele.",
                    variations = listOf("salone" to 2, "saloni" to 1)
                )
            )
        )
    }

    fun approximateIpaFor(code: String?, word: String): String {
        val iso = normalizeIsoCode(code)
        val clean = word.lowercase(Locale.ROOT).trim()
        if (clean.isBlank()) return "/.../"
        if (iso != italianIsoCode) {
            return "/${clean.replace(Regex("[^\\p{L}]"), "")}/"
        }
        val onlyLetters = clean.replace(Regex("[^a-zàèéìòóù]"), "")
        if (onlyLetters.isBlank()) return "/.../"
        val phonetic = onlyLetters
            .replace("gli", "ʎ")
            .replace("gn", "ɲ")
            .replace("sci", "ʃi")
            .replace("sce", "ʃe")
            .replace("chi", "ki")
            .replace("che", "ke")
            .replace("ghi", "ɡi")
            .replace("ghe", "ɡe")
            .replace("ci", "tʃi")
            .replace("ce", "tʃe")
            .replace("gi", "dʒi")
            .replace("ge", "dʒe")
            .replace("c", "k")
            .replace("g", "ɡ")
            .replace("qu", "kw")
            .replace("z", "ts")
            .replace("à", "a")
            .replace("è", "ɛ")
            .replace("é", "e")
            .replace("ì", "i")
            .replace("ò", "ɔ")
            .replace("ó", "o")
            .replace("ù", "u")
        return "/$phonetic/"
    }

    fun offlineLexiconHintsFor(code: String?): Map<String, Triple<String, String, String>> {
        if (normalizeIsoCode(code) != italianIsoCode) return emptyMap()
        return mapOf(
            "tempo" to Triple("tempo", "tempo", "Sostantivo"),
            "anima" to Triple("anima", "alma / espírito", "Sostantivo"),
            "mente" to Triple("mente", "mente / intelecto", "Sostantivo"),
            "pensiero" to Triple("pensiero", "pensamento / reflexão", "Sostantivo"),
            "virtù" to Triple("virtù", "virtude / excelência moral", "Sostantivo"),
            "natura" to Triple("natura", "natureza", "Sostantivo"),
            "ragione" to Triple("ragione", "razão / discernimento", "Sostantivo"),
            "silenzio" to Triple("silenzio", "silêncio", "Sostantivo"),
            "verità" to Triple("verità", "verdade", "Sostantivo"),
            "saggezza" to Triple("saggezza", "sabedoria", "Sostantivo"),
            "coraggio" to Triple("coraggio", "coragem", "Sostantivo"),
            "giustizia" to Triple("giustizia", "justiça", "Sostantivo"),
            "libertà" to Triple("libertà", "liberdade", "Sostantivo"),
            "destino" to Triple("destino", "destino", "Sostantivo"),
            "vivere" to Triple("vivere", "viver", "Verbo"),
            "pensare" to Triple("pensare", "pensar / refletir", "Verbo"),
            "cercare" to Triple("cercare", "buscar / procurar", "Verbo"),
            "comprendere" to Triple("comprendere", "compreender", "Verbo"),
            "ritornare" to Triple("ritornare", "retornar / voltar", "Verbo"),
            "osservare" to Triple("osservare", "observar / contemplar", "Verbo")
        )
    }

    fun dialogueLinesFor(isoCode: String, word1: String, word2: String, word3: String): List<String> =
        when (normalizeIsoCode(isoCode)) {
            "es" -> listOf(
                "¡Hola! ¿Tuviste ocasión de usar '$word1' hoy?",
                "Sí, por supuesto. También debemos practicar '$word2' pronto.",
                "¡Genial! ¿Podemos explorar '$word3' juntos?",
                "Sí, podemos hacerlo juntos.",
                "No, no quiero.",
                "Hasta luego."
            )
            "fr" -> listOf(
                "Bonjour ! As-tu eu l'occasion d'utiliser '$word1' aujourd'hui ?",
                "Oui, bien sûr. Nous devons aussi pratiquer '$word2' bientôt.",
                "Très bien ! Pouvons-nous explorer '$word3' ensemble ?",
                "Oui, nous pouvons le faire ensemble.",
                "Non, je ne veux pas.",
                "Au revoir."
            )
            "de" -> listOf(
                "Hallo! Hattest du heute Gelegenheit, '$word1' zu verwenden?",
                "Ja, natürlich. Wir sollten bald auch '$word2' üben.",
                "Super! Können wir '$word3' gemeinsam erkunden?",
                "Ja, wir können es gemeinsam tun.",
                "Nein, ich möchte nicht.",
                "Auf Wiedersehen."
            )
            "it" -> listOf(
                "Buongiorno! Hai avuto modo di $word1 oggi?",
                "Sì, certamente. Dobbiamo anche $word2 al più presto.",
                "Ottimo! Possiamo $word3 insieme?",
                "Sì, possiamo farlo insieme.",
                "No, non voglio.",
                "Arrivederci."
            )
            else -> listOf(
                "Hello! Did you get a chance to use '$word1' today?",
                "Yes, certainly. We should also practice '$word2' soon.",
                "Great! Can we explore '$word3' together?",
                "Yes, we can do it together.",
                "No, I do not want to.",
                "Goodbye."
            )
        }

    fun buildLocalSocraticReply(isoCode: String?, nextTarget: String): String =
        when (normalizeIsoCode(isoCode)) {
            "it" -> "Ottima osservazione! Nel contesto della nostra conversazione, come collegheresti questa idea alla parola '$nextTarget'?"
            "es" -> "¡Excelente observación! En el contexto de nuestra conversación, ¿cómo conectarías esta idea con la palabra '$nextTarget'?"
            "fr" -> "Excellente remarque ! Dans le contexte de notre conversation, comment relierais-tu cette idée au mot '$nextTarget' ?"
            "de" -> "Gute Beobachtung! Wie würdest du diese Idee in unserem Gespräch mit dem Wort '$nextTarget' verbinden?"
            else -> "Great observation! In the context of our conversation, how would you connect this idea to the word '$nextTarget'?"
        }

    fun buildLocalGradedStoryPair(isoCode: String?, words: List<String>): Pair<String, String> {
        val normalized = normalizeIsoCode(isoCode)
        val fallbackWords = if (normalized == "it") {
            listOf("casa", "tempo", "parlare", "vedere")
        } else {
            listOf("story", "time", "speak", "see")
        }
        val w0 = words.getOrElse(0) { fallbackWords[0] }
        val w1 = words.getOrElse(1) { fallbackWords[1] }
        val w2 = words.getOrElse(2) { fallbackWords[2] }
        val w3 = words.getOrElse(3) { fallbackWords[3] }
        val target = when (normalized) {
            "it" -> "All'ora del crepuscolo nella nostra grande $w0, ogni parola porta con sé il valore del $w1. Prima di $w2, impariamo a $w3 la bellezza nascosta nelle cose quotidiane."
            "es" -> "En la hora tranquila de nuestra $w0, cada palabra guarda el valor del $w1. Antes de $w2, aprendemos a $w3 la belleza en lo cotidiano."
            "fr" -> "À l'heure calme de notre $w0, chaque mot porte la valeur du $w1. Avant de $w2, nous apprenons à $w3 la beauté du quotidien."
            else -> "During a quiet hour in our $w0, every word carries the weight of $w1. Before we $w2, we learn to $w3 the subtle beauty in everyday life."
        }
        val pt = "Na hora serena em torno de \"$w0\", cada palavra carrega o valor de \"$w1\". Antes de \"$w2\", aprendemos a \"$w3\" a beleza oculta nas coisas cotidianas."
        return target to pt
    }

    fun preloadedItalianStories(): List<StoriaItem> = listOf(
        StoriaItem(
            id = "classic_marco_aurelio",
            titulo = "Pensieri: La Fortezza Interiore",
            tituloPt = "Meditações: A Fortaleza Interior",
            autore = "Marco Aurélio",
            epoca = "Filosofia Estoica",
            livello = "B2",
            icone = "🏛️",
            isCustomUpload = false,
            xpRecompensa = 80,
            paragrafos = listOf(
                ParagrafoStoria(
                    id = "ma_p1",
                    numero = 1,
                    testoIt = "Al mattino, quando fai fatica a svegliarti, tieni pronto questo pensiero: mi alzo per compiere l'opera di un essere umano. Perché dovrei lamentarmi se vado a fare ciò per cui sono nato?",
                    testoPt = "De manhã, quando tiver dificuldade para despertar, mantenha pronto este pensamento: levanto-me para cumprir a obra de um ser humano. Por que deveria me lamentar se vou fazer aquilo para o qual nasci?",
                    paroleGlossario = listOf(
                        ParolaGlossario("svegliarti", "svegliarsi", "acordar / despertar", "/zveʎˈʎarti/", "Verbo"),
                        ParolaGlossario("compiere", "compiere", "cumprir / realizar", "/ˈkompjere/", "Verbo"),
                        ParolaGlossario("lamentarmi", "lamentarsi", "lamentar-se / reclamar", "/lamenˈtarmi/", "Verbo"),
                        ParolaGlossario("pensiero", "pensiero", "pensamento / reflexão", "/penˈsjɛro/", "Sostantivo")
                    )
                ),
                ParagrafoStoria(
                    id = "ma_p2",
                    numero = 2,
                    testoIt = "Gli uomini cercano ritiri per sé stessi, in campagna, al mare o sui monti. Ma tutto ciò è superfluo: in qualsiasi momento tu voglia, puoi ritirarti dentro la tua stessa anima.",
                    testoPt = "Os homens buscam refúgios para si mesmos, no campo, no mar ou nas montanhas. Mas tudo isso é supérfluo: a qualquer momento que quiser, você pode retirar-se para dentro da sua própria alma.",
                    paroleGlossario = listOf(
                        ParolaGlossario("ritiri", "ritiro", "refúgio / retiro", "/riˈtiri/", "Sostantivo"),
                        ParolaGlossario("superfluo", "superfluo", "supérfluo / desnecessário", "/suˈpɛrfluo/", "Aggettivo"),
                        ParolaGlossario("qualsiasi", "qualsiasi", "qualquer", "/kwalˈsiasi/", "Aggettivo"),
                        ParolaGlossario("anima", "anima", "alma / espírito", "/ˈanima/", "Sostantivo")
                    )
                ),
                ParagrafoStoria(
                    id = "ma_p3",
                    numero = 3,
                    testoIt = "Nessun luogo è più sereno e libero da turbamenti della propria mente ben ordinata. Concediti spesso questo ritorno interiore e rinnova così la tua forza quotidiana.",
                    testoPt = "Nenhum lugar é mais sereno e livre de perturbações do que a própria mente bem ordenada. Conceda a si mesmo com frequência esse retorno interior e renove assim a sua força cotidiana.",
                    paroleGlossario = listOf(
                        ParolaGlossario("turbamenti", "turbamento", "perturbação / inquietação", "/turbaˈmenti/", "Sostantivo"),
                        ParolaGlossario("mente", "mente", "mente / intelecto", "/ˈmente/", "Sostantivo"),
                        ParolaGlossario("spesso", "spesso", "frequentemente / muitas vezes", "/ˈspesso/", "Avverbio"),
                        ParolaGlossario("rinnova", "rinnovare", "renovar / restaurar", "/rinˈnɔva/", "Verbo")
                    )
                )
            )
        ),
        StoriaItem(
            id = "classic_seneca",
            titulo = "Lettere a Lucilio: Il Valore del Tempo",
            tituloPt = "Cartas a Lucílio: O Valor do Tempo",
            autore = "Sêneca",
            epoca = "Filosofia Romana",
            livello = "B1",
            icone = "⏳",
            isCustomUpload = false,
            xpRecompensa = 80,
            paragrafos = listOf(
                ParagrafoStoria(
                    id = "sen_p1",
                    numero = 1,
                    testoIt = "Fai così, mio Lucilio: rivendica te stesso per te stesso, e il tempo che finora ti veniva tolto, sottratto o sfuggiva via, raccoglilo e custodiscilo con cura.",
                    testoPt = "Faça assim, meu Lucílio: reivindique a si mesmo para si mesmo, e o tempo que até agora lhe era tirado, subtraído ou escapava, recolha-o e guarde-o com cuidado.",
                    paroleGlossario = listOf(
                        ParolaGlossario("rivendica", "rivendicare", "reivindicar / reclamar posse", "/riˈvendika/", "Verbo"),
                        ParolaGlossario("finora", "finora", "até agora", "/fiˈnora/", "Avverbio"),
                        ParolaGlossario("sfuggiva", "sfuggire", "escapar / fugir", "/sfudˈdʒiva/", "Verbo"),
                        ParolaGlossario("custodiscilo", "custodire", "guardar / proteger", "/kustoˈdiʃʃilo/", "Verbo")
                    )
                ),
                ParagrafoStoria(
                    id = "sen_p2",
                    numero = 2,
                    testoIt = "La maggior parte della vita trascorre mentre facciamo il male, una gran parte mentre non facciamo nulla, e tutta la vita scorre mentre facciamo altro rispetto a ciò che dovremmo.",
                    testoPt = "A maior parte da vida transcorre enquanto fazemos o mal, grande parte enquanto não fazemos nada, e toda a vida escoa enquanto fazemos outra coisa além do que deveríamos.",
                    paroleGlossario = listOf(
                        ParolaGlossario("trascorre", "trascorrere", "transcorrer / passar", "/trasˈkorre/", "Verbo"),
                        ParolaGlossario("nulla", "nulla", "nada", "/ˈnulla/", "Sostantivo"),
                        ParolaGlossario("scorre", "scorrere", "escoar / fluir", "/ˈskorre/", "Verbo")
                    )
                ),
                ParagrafoStoria(
                    id = "sen_p3",
                    numero = 3,
                    testoIt = "Nessuno stima il tempo quanto merita; lo usiamo come se fosse gratuito, ma in verità è l'unico bene che neppure la persona più riconoscente può restituire.",
                    testoPt = "Ninguém valoriza o tempo tanto quanto ele merece; nós o usamos como se fosse gratuito, mas na verdade é o único bem que nem mesmo a pessoa mais grata pode devolver.",
                    paroleGlossario = listOf(
                        ParolaGlossario("stima", "stimare", "estimar / valorizar", "/ˈstima/", "Verbo"),
                        ParolaGlossario("gratuito", "gratuito", "gratuito / sem custo", "/ɡraˈtuito/", "Aggettivo"),
                        ParolaGlossario("riconoscente", "riconoscente", "grato / agradecido", "/rikonoʃˈʃɛnte/", "Aggettivo"),
                        ParolaGlossario("restituire", "restituire", "devolver / restituir", "/restituˈire/", "Verbo")
                    )
                )
            )
        ),
        StoriaItem(
            id = "classic_platao",
            titulo = "Apologia e Simposio: La Meraviglia della Ricerca",
            tituloPt = "Apologia e Banquete: O Espanto da Busca",
            autore = "Platão",
            epoca = "Filosofia Clássica",
            livello = "C1",
            icone = "🦉",
            isCustomUpload = false,
            xpRecompensa = 80,
            paragrafos = listOf(
                ParagrafoStoria(
                    id = "pl_p1",
                    numero = 1,
                    testoIt = "La meraviglia è davvero la passione propria del filosofo: non esiste altro principio della filosofia se non questo stupore davanti all'ordine nascosto delle cose.",
                    testoPt = "O espanto admirado é verdadeiramente a paixão própria do filósofo: não existe outro princípio da filosofia senão essa admiração diante da ordem oculta das coisas.",
                    paroleGlossario = listOf(
                        ParolaGlossario("meraviglia", "meraviglia", "maravilha / espanto filosófico", "/meraˈviʎʎa/", "Sostantivo"),
                        ParolaGlossario("principio", "principio", "princípio / origem", "/prinˈtʃipjo/", "Sostantivo"),
                        ParolaGlossario("stupore", "stupore", "assombro / admiração", "/stuˈpore/", "Sostantivo"),
                        ParolaGlossario("nascosto", "nascosto", "oculto / escondido", "/nasˈkɔsto/", "Aggettivo")
                    )
                ),
                ParagrafoStoria(
                    id = "pl_p2",
                    numero = 2,
                    testoIt = "Una vita senza ricerca non è degna di essere vissuta dall'essere umano. Interrogare le proprie certezze significa aprire la strada verso una conoscenza autentica e condivisa.",
                    testoPt = "Uma vida sem exame e investigação não é digna de ser vivida pelo ser humano. Interrogar as próprias certezas significa abrir o caminho rumo a um conhecimento autêntico e compartilhado.",
                    paroleGlossario = listOf(
                        ParolaGlossario("ricerca", "ricerca", "busca / investigação", "/riˈtʃerka/", "Sostantivo"),
                        ParolaGlossario("degna", "degno", "digno", "/ˈdeɲɲa/", "Aggettivo"),
                        ParolaGlossario("certezze", "certezza", "certeza / convicção", "/tʃerˈtettse/", "Sostantivo"),
                        ParolaGlossario("condivisa", "condiviso", "compartilhado", "/kondiˈviza/", "Aggettivo")
                    )
                ),
                ParagrafoStoria(
                    id = "pl_p3",
                    numero = 3,
                    testoIt = "Chi riconosce i confini del proprio sapere non si lascia ingannare dall'apparenza, ma coltiva ogni giorno il dialogo paziente e la cura costante dell'intelletto.",
                    testoPt = "Quem reconhece os limites do próprio saber não se deixa enganar pela aparência, mas cultiva todos os dias o diálogo paciente e o cuidado constante do intelecto.",
                    paroleGlossario = listOf(
                        ParolaGlossario("confini", "confine", "limites / fronteiras", "/konˈfini/", "Sostantivo"),
                        ParolaGlossario("ingannare", "ingannare", "enganar / iludir", "/inɡanˈnare/", "Verbo"),
                        ParolaGlossario("paziente", "paziente", "paciente", "/patˈtsjɛnte/", "Aggettivo"),
                        ParolaGlossario("intelletto", "intelletto", "intelecto / razão", "/intelˈlɛtto/", "Sostantivo")
                    )
                )
            )
        )
    )
}
