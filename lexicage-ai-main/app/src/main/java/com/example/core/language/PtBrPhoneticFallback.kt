package com.example.core.language

import androidx.compose.runtime.Immutable
import java.util.Locale

/**
 * Estimativa fonética estruturada por idioma e adaptada para falantes de Português do Brasil
 * (E60 / E2 — RF-206, RF-209, RF-251), cobrindo todos os 11 idiomas de estudo do app.
 */
@Immutable
data class PtBrPronunciationEstimate(
    val syllabicPtBr: String,
    val articulationTipPtBr: String,
    val nativeReadingHint: String = ""
)

object PtBrPhoneticFallback {

    private const val MAX_OUTPUT_LEN = 120

    private val EDGE_PUNCTUATION = Regex("""^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$""")
    private val NON_LATIN_SCRIPT = Regex("""[\p{IsHan}\p{IsHiragana}\p{IsKatakana}\p{IsHangul}\p{IsCyrillic}\p{IsArabic}\p{IsHebrew}\p{IsThai}\p{IsDevanagari}\p{IsGreek}]""")
    private val HIRAGANA_KATAKANA = Regex("""[\p{IsHiragana}\p{IsKatakana}]""")
    private val CYRILLIC_SCRIPT = Regex("""\p{IsCyrillic}""")
    private val THAI_SCRIPT = Regex("""\p{IsThai}""")
    private val HAN_SCRIPT = Regex("""\p{IsHan}""")
    private val VOWEL_GROUP = Regex("""[aeiouyàáâãäèéêëìíîïòóôõöùúûü]+""")

    fun estimate(languageCode: String?, word: String): PtBrPronunciationEstimate {
        val clean = word.trim().replace(EDGE_PUNCTUATION, "").trim()
        if (clean.isBlank()) {
            return PtBrPronunciationEstimate("", "")
        }

        val iso = LanguageCatalog.normalizeIsoCode(languageCode)
            ?: languageCode?.trim()?.lowercase(Locale.ROOT)?.substringBefore('-')?.substringBefore('_')
            ?: ""

        // Scripts não latinos tratados por motor dedicado por idioma
        if (CYRILLIC_SCRIPT.containsMatchIn(clean) && !HAN_SCRIPT.containsMatchIn(clean)) {
            return estimateRussianCyrillic(clean)
        }
        if (iso == "ja" && HIRAGANA_KATAKANA.containsMatchIn(clean) && !HAN_SCRIPT.containsMatchIn(clean)) {
            return estimateJapaneseKana(clean)
        }
        if (THAI_SCRIPT.containsMatchIn(clean)) {
            return PtBrPronunciationEstimate(
                syllabicPtBr = clean.take(MAX_OUTPUT_LEN),
                articulationTipPtBr = "Tailandês usa 5 tons e consoantes aspiradas ('ph/th/kh'). Ouça o áudio lento (0,65x) e use 'Enriquecer com IA' para a leitura fonética em PT-BR."
            )
        }
        if (NON_LATIN_SCRIPT.containsMatchIn(clean)) {
            val langTip = when (iso) {
                "zh" -> "Mandarim distingue 4 tons + som neutro que mudam o sentido. Ouça o áudio lento (0,65x) e use 'Enriquecer com IA' para ver Pinyin e leitura PT-BR."
                "ja" -> "Japonês combina leitura de Kanji e ritmo uniforme (moras). Ouça o áudio lento (0,65x) e use 'Enriquecer com IA' para leitura fonética detalhada em PT-BR."
                else -> "Ouça o áudio lento (0,65x) e use 'Enriquecer com IA' para leitura fonética detalhada em PT-BR."
            }
            return PtBrPronunciationEstimate(
                syllabicPtBr = clean.take(MAX_OUTPUT_LEN),
                articulationTipPtBr = langTip
            )
        }

        val lower = clean.lowercase(Locale.ROOT)
        val (phoneticRaw, defaultStressFromEnd, tip) = when (iso) {
            "en" -> estimateEnglish(lower)
            "it" -> estimateItalian(lower)
            "fr" -> estimateFrench(lower)
            "es" -> estimateSpanish(lower)
            "de" -> estimateGerman(lower)
            "pt" -> estimateEuropeanPortuguese(lower)
            "nb" -> estimateNorwegian(lower)
            "zh" -> estimateMandarinPinyin(lower)
            "ru" -> estimateRussianRomanized(lower)
            "ja" -> estimateJapaneseRomaji(lower)
            "th" -> estimateThaiRomanized(lower)
            else -> Triple(lower, 1, "")
        }

        val syllabic = formatSyllabicWithStress(
            phonetic = phoneticRaw,
            originalWord = clean,
            defaultStressFromEnd = defaultStressFromEnd
        ).take(MAX_OUTPUT_LEN)

        return PtBrPronunciationEstimate(
            syllabicPtBr = syllabic,
            articulationTipPtBr = tip
        )
    }

    /**
     * Regras fonéticas especializadas por idioma injetadas no prompt de enriquecimento da IA.
     */
    fun languagePhoneticPromptRule(languageCode: String?): String {
        return when (LanguageCatalog.normalizeIsoCode(languageCode)) {
            "it" -> "Idioma ITALIANO: em `pronunciationPtBr` destaque consoantes duplas (ex.: 'no-T-te'), 'c/g' antes de 'e/i' como 'tch/dj', 'gli' como 'lhi', 'gn' como 'nh', 'sc+e/i' como 'xê/xi'. Em `articulationTipPtBr`, oriente sobre vogais abertas/fechadas e consoante dupla."
            "en" -> "Idioma INGLÊS: em `pronunciationPtBr` evite vogal extra no fim (ex.: 'stop' = 'stóp', não 'istópi'); use 'dj/tch/x/z' fiéis. Em `articulationTipPtBr`, oriente sobre 'th' interdental, 'r' retroflexo ou vogais curtas/longas."
            "es" -> "Idioma ESPANHOL: em `pronunciationPtBr` mostre 'j/g+e,i' como 'rr' forte, 'll' como 'lh/i', 'ñ' como 'nh', 'z/c+e,i' como 's/th' e 'v' próximo a 'b' suave. Em `articulationTipPtBr`, oriente sobre vibração do 'rr' ou 'd' intervocálico."
            "fr" -> "Idioma FRANCÊS: em `pronunciationPtBr` não pronuncie consoantes finais mudas ('s,t,d,x,p'), marque 'u' arredondado e nasais francesas. Em `articulationTipPtBr`, explique biquinho do 'u', 'e' fechado/aberto ou 'r' gutural suave."
            "de" -> "Idioma ALEMÃO: em `pronunciationPtBr` marque 'sch' como 'x', 'sp/st' iniciais como 'xp/xt', 'ei' como 'ai', 'eu/äu' como 'ói', 'v' como 'f', 'w' como 'v' e 'z' como 'ts'. Em `articulationTipPtBr`, oriente sobre 'ü/ö' ou 'ch' após 'e/i' vs 'a/o/u'."
            "pt" -> "Idioma PORTUGUÊS EUROPEU (pt-PT): em `pronunciationPtBr` indique vogais átonas muito reduzidas/quase mudas e 's/z' final chiado ('x/j'). Em `articulationTipPtBr`, destaque o ritmo consonantal de Portugal."
            "ru" -> "Idioma RUSSO: em `pronunciation` forneça transliteração + IPA; em `pronunciationPtBr` aplique redução de 'о' átono para 'a' e marque consoantes duras/palatalizadas ('щ/ш/ж/ц/х/ы'). Em `articulationTipPtBr`, oriente sobre 'ы' (i retraído) ou 'х' gutural."
            "ja" -> "Idioma JAPONÊS: em `pronunciation` forneça Hiragana/Katakana + Romaji; em `pronunciationPtBr` divida em moras curtas ('su-MI-ma-sen', vogais longas dobradas, 'r' suave como 'r' de 'arara'). Em `articulationTipPtBr`, oriente sobre sílabas curtas sem acento exagerado e 'u' quase mudo em 'su/desu'."
            "zh" -> "Idioma CHINÊS (MANDARIM): em `pronunciation` inclua Pinyin COM marcas tonais; em `pronunciationPtBr` indique tom (ex.: 'ni-RRAU [3º tom]') e explique sons 'zh/ch/sh/q/x/j/ü'. Em `articulationTipPtBr`, explique o contorno do tom da palavra e posição da língua."
            "nb" -> "Idioma NORUEGUÊS (BOKMÅL): em `pronunciationPtBr` aplique 'kj/skj/rs' como 'x/xh', 'y' arredondado, 'ø' como 'ê' fechado, 'å' como 'ó', 'gj/hj/lj' como 'i'. Em `articulationTipPtBr`, oriente sobre melodia tonal ou vogais 'y/ø/æ'."
            "th" -> "Idioma TAILANDÊS: em `pronunciation` inclua RTGS/IPA + indicação de tom; em `pronunciationPtBr` separe sílabas com pausa glotal/aspiração ('kh/ph/th') e indique o tom (médio, baixo, descendente, alto, ascendente). Em `articulationTipPtBr`, explique aspiração e duração vocálica curta vs longa."
            else -> "Adapte `pronunciationPtBr` à pronúncia autêntica nativa sem brasileirismos enganosos."
        }
    }

    private fun estimateEnglish(lower: String): Triple<String, Int, String> {
        var s = lower
        val tips = mutableListOf<String>()
        if (s.contains("th")) {
            tips += "Língua levemente entre os dentes no 'th', sem encostar nos lábios."
        } else if (s.startsWith("h")) {
            tips += "H inicial soprado suave, como o 'r' de 'rato'."
        } else if (s.contains("r")) {
            tips += "Enrole levemente a ponta da língua para trás no 'r', sem tocar o céu da boca."
        } else if (Regex("""[ptkbdg]$""").containsMatchIn(s)) {
            tips += "Corte a consoante final de forma seca, sem adicionar som de 'i' no final."
        }

        s = s.replace("tion", "xãn")
            .replace("sion", "jãn")
            .replace("cious", "xãs")
            .replace("tious", "xãs")
            .replace("ought", "ót")
            .replace("aught", "ót")
            .replace("ough", "óf")
            .replace("igh", "ai")
            .replace("ph", "f")
            .replace("sh", "x")
            .replace("ch", "tch")
            .replace("qu", "ku")
            .replace(Regex("""^kn"""), "n")
            .replace(Regex("""^wr"""), "r")
            .replace("wh", "u")
            .replace("th", "t")
            .replace("ee", "i")
            .replace("ea", "i")
            .replace("oo", "u")
            .replace("ai", "ei")
            .replace("ay", "ei")
            .replace("ow", "au")
            .replace("ou", "au")
            .replace("aw", "ó")
            .replace("au", "ó")
            .replace("w", "u")
            .replace(Regex("""([^aeiou])e$"""), "$1")
            .replace(Regex("""^h"""), "r")
            .replace("j", "dj")

        val stressFromEnd = if (s.length <= 4) 0 else 1
        return Triple(s, stressFromEnd, tips.firstOrNull().orEmpty())
    }

    private fun estimateItalian(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            Regex("""([bcdfglmnpqrstvz])\1""").containsMatchIn(lower) ->
                "Prolongue levemente a consoante dobrada antes de soltar a sílaba."
            lower.contains("gli") || lower.contains("gn") ->
                "'gli' soa como 'lhi' em 'filho' e 'gn' como 'nh' em 'banho'."
            lower.contains("ci") || lower.contains("ce") || lower.contains("gi") || lower.contains("ge") ->
                "'c/g' antes de 'e/i' têm som firme de 'tch/dj'."
            lower.contains("z") ->
                "'z' soa firme como 'ts' (ou 'dz' em início de algumas palavras)."
            else -> "Pronuncie todas as vogais finais com clareza, sem reduzir para 'i/u'."
        }

        s = s.replace("gli", "lhi")
            .replace("gn", "nh")
            .replace("sci", "xi")
            .replace("sce", "xê")
            .replace("chi", "ki")
            .replace("che", "kê")
            .replace("ghi", "gui")
            .replace("ghe", "guê")
            .replace("cia", "tcha")
            .replace("cio", "tcho")
            .replace("ciu", "tchu")
            .replace("gia", "dja")
            .replace("gio", "djô")
            .replace("giu", "dju")
            .replace("ci", "tchi")
            .replace("ce", "tchê")
            .replace("gi", "dji")
            .replace("ge", "djê")
            .replace("qu", "ku")
            .replace("z", "ts")

        val stressFromEnd = if (Regex("""[àèéìòóù]$""").containsMatchIn(lower)) 0 else 1
        return Triple(s, stressFromEnd, tip)
    }

    private fun estimateFrench(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            lower.contains("u") && !lower.contains("ou") ->
                "Faça biquinho de 'u' enquanto pronuncia 'i'."
            lower.contains("r") ->
                "'r' suave no fundo da garganta, como um 'rr' leve."
            else -> "Em francês, a sílaba tônica vai quase sempre para a última sílaba falada."
        }

        s = s.replace("eau", "ô")
            .replace("au", "ô")
            .replace("ou", "u")
            .replace("oi", "uá")
            .replace("eu", "ê")
            .replace("œu", "ê")
            .replace("ai", "ê")
            .replace("ei", "ê")
            .replace("ch", "x")
            .replace("gn", "nh")
            .replace("qu", "k")
            .replace("ph", "f")
            .replace(Regex("""e$"""), "")
            .let { str ->
                if (str.length > 2) str.replace(Regex("""[stdxpz]$"""), "") else str
            }

        return Triple(s.ifBlank { lower }, 0, tip)
    }

    private fun estimateSpanish(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            lower.contains("j") || lower.contains("ge") || lower.contains("gi") ->
                "'j' e 'g+e/i' têm som raspado forte na garganta, parecido com 'rr'."
            lower.contains("rr") ->
                "Vibre bem a ponta da língua no 'rr'."
            lower.contains("v") ->
                "'v' em espanhol é suave, quase um 'b' leve sem fechar totalmente os lábios."
            else -> "Vogais curtas e nítidas; não nasalize vogais antes de 'm/n' no meio."
        }

        s = s.replace("ll", "lh")
            .replace("ñ", "nh")
            .replace("ch", "tch")
            .replace("qu", "k")
            .replace("gue", "guê")
            .replace("gui", "gui")
            .replace("ge", "rrê")
            .replace("gi", "rri")
            .replace("j", "rr")
            .replace("ce", "sê")
            .replace("ci", "si")
            .replace("z", "s")

        val accentFinal = Regex("""[áéíóú]$""").containsMatchIn(lower)
        val endsInConsonantNotNS = Regex("""[^aeiouáéíóúns]$""").containsMatchIn(lower)
        val stressFromEnd = if (accentFinal || endsInConsonantNotNS) 0 else 1
        return Triple(s, stressFromEnd, tip)
    }

    private fun estimateGerman(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            lower.contains("ü") || lower.contains("ö") ->
                "Em 'ü'/'ö', arredonde os lábios enquanto fala 'i'/'ê'."
            lower.contains("ch") ->
                "'ch' soa soprado suave (após e/i) ou gutural (após a/o/u)."
            lower.startsWith("sp") || lower.startsWith("st") ->
                "'sp/st' no início da palavra soam como 'xp/xt'."
            else -> "Consoantes finais são firmes; mantenha a tônica forte no início do radical."
        }

        s = s.replace("tsch", "tch")
            .replace("sch", "x")
            .replace(Regex("""^sp"""), "xp")
            .replace(Regex("""^st"""), "xt")
            .replace("ei", "ai")
            .replace("ai", "ai")
            .replace("eu", "ói")
            .replace("äu", "ói")
            .replace("ie", "i")
            .replace("ä", "é")
            .replace("ö", "ê")
            .replace("ü", "i")
            .replace("ß", "ss")
            .replace("qu", "kv")
            .replace("w", "v")
            .replace("v", "f")
            .replace("z", "ts")
            .replace("j", "i")

        return Triple(s, Int.MAX_VALUE, tip)
    }

    private fun estimateEuropeanPortuguese(lower: String): Triple<String, Int, String> {
        var s = lower
            .replace("nh", "nh")
            .replace("lh", "lh")
            .replace("ch", "x")
            .replace(Regex("""[sz]$"""), "x")
        val tip = "Em Portugal, vogais não tônicas ficam bem fechadas/curtas e o 's' final tem chiado ('x')."
        val stressFromEnd = if (Regex("""[áéíóúâêô]$|[lrxz]$""").containsMatchIn(lower)) 0 else 1
        return Triple(s, stressFromEnd, tip)
    }

    private fun estimateNorwegian(lower: String): Triple<String, Int, String> {
        val tip = when {
            lower.contains("kj") || lower.contains("skj") || lower.contains("ø") || lower.contains("æ") ->
                "'kj/skj' soam como 'x' suave; 'ø' é um 'ê' com lábios arredondados e 'å' soa 'ó'."
            lower.contains("y") ->
                "Em 'y', pronuncie 'i' fazendo biquinho de 'u'."
            else -> "Norueguês tem ritmo musical; consoantes duplas encurtam a vogal anterior."
        }
        val s = lower
            .replace("skj", "x")
            .replace("kj", "x")
            .replace("rs", "x")
            .replace("gj", "i")
            .replace("hj", "i")
            .replace("lj", "i")
            .replace("sj", "x")
            .replace("sk", "x")
            .replace("ø", "ê")
            .replace("æ", "é")
            .replace("å", "ó")
            .replace("y", "i")
            .replace("j", "i")
        return Triple(s, 1, tip)
    }

    private fun estimateRussianRomanized(lower: String): Triple<String, Int, String> =
        Triple(lower, 1, "Em russo, o 'o' fora da sílaba tônica soa como 'a' e 'х' é soprado forte na garganta.")

    private fun estimateMandarinPinyin(lower: String): Triple<String, Int, String> {
        val s = lower
            .replace("zh", "dj")
            .replace("ch", "tch")
            .replace("sh", "x")
            .replace("q", "tch")
            .replace("x", "x")
            .replace("c", "ts")
            .replace("z", "dz")
        val tip = "Mandarim varia o significado pelos 4 tons; 'q/x' mantêm a língua baixa atrás dos dentes."
        return Triple(s, 0, tip)
    }

    private fun estimateJapaneseRomaji(lower: String): Triple<String, Int, String> {
        val s = lower
            .replace("sh", "x")
            .replace("ch", "tch")
            .replace("ts", "ts")
            .replace("j", "dj")
            .replace("fu", "fu")
            .replace("r", "r")
        return Triple(s, 1, "Fale em sílabas curtas de duração igual (moras); 'r' japonês é suave como em 'arara'.")
    }

    private fun estimateThaiRomanized(lower: String): Triple<String, Int, String> =
        Triple(lower, 0, "Tailandês diferencia consoantes aspiradas ('kh/ph/th') e 5 tons musicais.")

    private fun estimateRussianCyrillic(clean: String): PtBrPronunciationEstimate {
        val map = mapOf(
            'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d",
            'е' to "iê", 'ё' to "iô", 'ж' to "j", 'з' to "z", 'и' to "i",
            'й' to "i", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n",
            'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t",
            'у' to "u", 'ф' to "f", 'х' to "rr", 'ц' to "ts", 'ч' to "tch",
            'ш' to "x", 'щ' to "xtch", 'ъ' to "", 'ы' to "i", 'ь' to "",
            'э' to "é", 'ю' to "iu", 'я' to "ia"
        )
        val raw = buildString {
            for (ch in clean.lowercase(Locale.ROOT)) {
                append(map[ch] ?: ch)
            }
        }
        val formatted = formatSyllabicWithStress(raw, clean, defaultStressFromEnd = 1)
            .take(MAX_OUTPUT_LEN)
        return PtBrPronunciationEstimate(
            syllabicPtBr = formatted.ifBlank { clean.take(MAX_OUTPUT_LEN) },
            articulationTipPtBr = "Em russo, o 'о' sem acento tônico reduz para som de 'a', e 'р' é vibrado na ponta da língua."
        )
    }

    private fun estimateJapaneseKana(clean: String): PtBrPronunciationEstimate {
        val pairs = listOf(
            "きゃ" to "kia", "きゅ" to "kiu", "きょ" to "kio",
            "しゃ" to "xa", "しゅ" to "xu", "しょ" to "xo",
            "ちゃ" to "tcha", "ちゅ" to "tchu", "ちょ" to "tcho",
            "じゃ" to "dja", "じゅ" to "dju", "じょ" to "djo",
            "シャ" to "xa", "シュ" to "xu", "ショ" to "xo",
            "チャ" to "tcha", "チュ" to "tchu", "チョ" to "tcho",
            "ジャ" to "dja", "ジュ" to "dju", "ジョ" to "djo",
            "し" to "xi", "ち" to "tchi", "つ" to "tsu", "ふ" to "fu", "じ" to "dji",
            "シ" to "xi", "チ" to "tchi", "ツ" to "tsu", "フ" to "fu", "ジ" to "dji",
            "あ" to "a", "い" to "i", "う" to "u", "え" to "e", "お" to "o",
            "か" to "ka", "き" to "ki", "く" to "ku", "け" to "ke", "こ" to "ko",
            "さ" to "sa", "す" to "su", "せ" to "se", "そ" to "so",
            "た" to "ta", "て" to "te", "と" to "to",
            "な" to "na", "に" to "ni", "ぬ" to "nu", "ね" to "ne", "の" to "no",
            "は" to "ra", "ひ" to "ri", "へ" to "re", "ほ" to "ro",
            "ま" to "ma", "み" to "mi", "む" to "mu", "め" to "me", "も" to "mo",
            "や" to "ia", "ゆ" to "iu", "よ" to "io",
            "ら" to "ra", "り" to "ri", "る" to "ru", "れ" to "re", "ろ" to "ro",
            "わ" to "wa", "を" to "o", "ん" to "n",
            "が" to "ga", "ぎ" to "gui", "ぐ" to "gu", "げ" to "gue", "ご" to "go",
            "ざ" to "za", "ず" to "zu", "ぜ" to "ze", "ぞ" to "zo",
            "だ" to "da", "で" to "de", "ど" to "do",
            "ば" to "ba", "び" to "bi", "ぶ" to "bu", "べ" to "be", "ぼ" to "bo",
            "ぱ" to "pa", "ぴ" to "pi", "ぷ" to "pu", "ぺ" to "pe", "ぽ" to "po",
            "ア" to "a", "イ" to "i", "ウ" to "u", "エ" to "e", "オ" to "o",
            "カ" to "ka", "キ" to "ki", "ク" to "ku", "ケ" to "ke", "コ" to "ko",
            "サ" to "sa", "ス" to "su", "セ" to "se", "ソ" to "so",
            "タ" to "ta", "テ" to "te", "ト" to "to",
            "ナ" to "na", "ニ" to "ni", "ヌ" to "nu", "ネ" to "ne", "ノ" to "no",
            "ハ" to "ra", "ヒ" to "ri", "ヘ" to "re", "ホ" to "ro",
            "マ" to "ma", "ミ" to "mi", "ム" to "mu", "メ" to "me", "モ" to "mo",
            "ヤ" to "ia", "ユ" to "iu", "ヨ" to "io",
            "ラ" to "ra", "リ" to "ri", "ル" to "ru", "レ" to "re", "ロ" to "ro",
            "ワ" to "wa", "ヲ" to "o", "ン" to "n", "ー" to ""
        ).associate { it }

        val moras = mutableListOf<String>()
        var idx = 0
        while (idx < clean.length) {
            val two = if (idx + 1 < clean.length) clean.substring(idx, idx + 2) else null
            if (two != null && pairs.containsKey(two)) {
                pairs[two]?.takeIf { it.isNotEmpty() }?.let { moras += it }
                idx += 2
            } else {
                val one = clean.substring(idx, idx + 1)
                val mapped = pairs[one]
                if (mapped != null) {
                    if (mapped.isNotEmpty()) moras += mapped
                } else {
                    moras += one
                }
                idx += 1
            }
        }
        val joined = moras.joinToString("-").uppercase(Locale.ROOT).take(MAX_OUTPUT_LEN)
        return PtBrPronunciationEstimate(
            syllabicPtBr = joined.ifBlank { clean.take(MAX_OUTPUT_LEN) },
            articulationTipPtBr = "Japonês usa sílabas (moras) de mesma duração; 'r' é suave como em 'arara' e 'h' inicial é soprado."
        )
    }

    private fun formatSyllabicWithStress(
        phonetic: String,
        originalWord: String,
        defaultStressFromEnd: Int
    ): String {
        val cleaned = phonetic.replace(Regex("""[^a-zA-Zà-üÀ-Ü'-]"""), "").trim()
        if (cleaned.isBlank()) return originalWord.uppercase(Locale.ROOT)

        val syllables = splitIntoSyllables(cleaned)
        if (syllables.isEmpty()) return cleaned.uppercase(Locale.ROOT)
        if (syllables.size == 1) return syllables[0].uppercase(Locale.ROOT)

        val accentedIdx = syllables.indexOfFirst { Regex("""[àáâãéêíòóôõúüÀÁÂÃÉÊÍÒÓÔÕÚ]""").containsMatchIn(it) }
        val stressIdx = when {
            accentedIdx >= 0 -> accentedIdx
            defaultStressFromEnd == Int.MAX_VALUE -> 0
            else -> (syllables.size - 1 - defaultStressFromEnd).coerceIn(0, syllables.lastIndex)
        }

        return syllables.mapIndexed { idx, syl ->
            if (idx == stressIdx) syl.uppercase(Locale.ROOT) else syl.lowercase(Locale.ROOT)
        }.joinToString("-")
    }

    private fun splitIntoSyllables(text: String): List<String> {
        val matches = VOWEL_GROUP.findAll(text).toList()
        if (matches.isEmpty()) return listOf(text)
        if (matches.size == 1) return listOf(text)

        val result = mutableListOf<String>()
        var start = 0
        for (i in 0 until matches.lastIndex) {
            val currEnd = matches[i].range.last + 1
            val nextStart = matches[i + 1].range.first
            val consonantsBetween = nextStart - currEnd
            val between = if (consonantsBetween > 0) {
                text.substring(currEnd, nextStart).lowercase(Locale.ROOT)
            } else {
                ""
            }
            val inseparableDigraph = setOf("lh", "nh", "ch", "dj", "tch", "qu", "gu", "xtch")
            val cut = when {
                consonantsBetween <= 0 -> currEnd
                consonantsBetween == 1 -> currEnd
                between in inseparableDigraph -> currEnd
                else -> currEnd + 1
            }
            if (cut > start && cut <= text.length) {
                result += text.substring(start, cut)
                start = cut
            }
        }
        if (start < text.length) {
            result += text.substring(start)
        }
        return result.filter { it.isNotBlank() }
    }
}
