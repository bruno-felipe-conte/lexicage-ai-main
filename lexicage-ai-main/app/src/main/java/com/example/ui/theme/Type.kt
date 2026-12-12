package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Famílias tipográficas pré-alocadas do Atelier Editorial Contemporâneo.
 * Evita recriação de FontFamily durante recomposições.
 *
 * Pesos reais via variable fonts (google/fonts, licença SIL OFL 1.1 — textos em `docs/licenses/fonts`):
 * - `plus_jakarta_sans_vf.ttf` (eixo `wght` 200–800) → `Ui` declara 400, 500, 600, 700 e 800;
 * - `lora_vf.ttf` (eixo `wght` 400–700) → `Reading` declara 400–700 (pesos fora da faixa caem no
 *   mais próximo declarado: 800/900 resolvem para 700);
 * - `jetbrains_mono_vf.ttf` (eixo `wght` 100–800) → `Mono` declara 400, 500 e 700 (600 resolve para 700).
 *
 * Em API 26+ cada peso é um `Font(R.font.x_vf, weight = W, variationSettings = wght(W))`, então
 * `Medium`/`SemiBold`/`Bold` são desenhados com os contornos reais da fonte, sem negrito sintético.
 * Em API 24–25 a plataforma não aplica eixos de variação: cada família mantém só o arquivo estático
 * de peso 400 (`lora.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf`) como `FontWeight.Normal`,
 * para que o Compose continue sintetizando negrito em 600/700 (500 é desenhado como 400 nessas versões;
 * por isso os rótulos usam [LabelEmphasisWeight], que vira `SemiBold` abaixo da API 26).
 */
object LexiFonts {
    val Reading: FontFamily = variableFontFamily(
        variableRes = R.font.lora_vf,
        staticRes = R.font.lora,
        weights = listOf(FontWeight.W400, FontWeight.W500, FontWeight.W600, FontWeight.W700)
    )
    val Ui: FontFamily = variableFontFamily(
        variableRes = R.font.plus_jakarta_sans_vf,
        staticRes = R.font.plus_jakarta_sans,
        weights = listOf(FontWeight.W400, FontWeight.W500, FontWeight.W600, FontWeight.W700, FontWeight.W800)
    )
    val Mono: FontFamily = variableFontFamily(
        variableRes = R.font.jetbrains_mono_vf,
        staticRes = R.font.jetbrains_mono,
        weights = listOf(FontWeight.W400, FontWeight.W500, FontWeight.W700)
    )
}

/**
 * API 26+: uma instância nomeada da variable font por peso (eixo `wght` fixado em [weights]).
 * API < 26: apenas o arquivo estático 400 declarado como `FontWeight.Normal` (negrito sintético).
 */
@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(
    variableRes: Int,
    staticRes: Int,
    weights: List<FontWeight>
): FontFamily =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        FontFamily(
            weights.map { weight ->
                Font(
                    resId = variableRes,
                    weight = weight,
                    style = FontStyle.Normal,
                    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
                )
            }
        )
    } else {
        FontFamily(Font(staticRes, FontWeight.Normal, FontStyle.Normal))
    }

/**
 * Peso de ênfase dos rótulos (botões, labels, chips e metadados).
 *
 * API 26+: `Medium` (500), desenhado de verdade pela variable font. API 24–25: só existe o arquivo
 * estático 400, e 500 seria desenhado como texto comum (o Compose só sintetiza negrito a partir de
 * 600); por isso usa `SemiBold` (600, negrito sintético), preservando a ênfase que esses rótulos
 * tinham antes das variable fonts.
 */
internal val LabelEmphasisWeight: FontWeight =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) FontWeight.Medium else FontWeight.SemiBold

/**
 * Escala M3 completa. Plus Jakarta Sans (`LexiFonts.Ui`) em display, headline, title e label;
 * Lora (`LexiFonts.Reading`) apenas no corpo de leitura (bodyLarge/bodyMedium).
 *
 * Pesos conforme o relatório de tipografia: `labelLarge` (botões) em `Medium` (500), agora renderizado
 * de verdade pela variable font em API 26+ (ver [LexiFonts]); em API 24–25 os labels usam
 * [LabelEmphasisWeight] (`SemiBold` sintético) para não perderem a ênfase.
 */
val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.Normal,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.15).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = LexiFonts.Reading,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = LexiFonts.Reading,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelLarge = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = LabelEmphasisWeight,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = LabelEmphasisWeight,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = LabelEmphasisWeight,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )
)

/**
 * Estilos semânticos além da escala M3, para a conversa e chips.
 * Uso: `style = LexiTextStyles.chatBody` ou `style = MaterialTheme.typography.chatBody`.
 */
object LexiTextStyles {
    /** Texto dos balões de conversa (leitura): Lora 15/22. */
    val chatBody: TextStyle = TextStyle(
        fontFamily = LexiFonts.Reading,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    )

    /** Metadados da conversa (hora, modelo, tok/s): Jakarta 12/16. */
    val chatMeta: TextStyle = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = LabelEmphasisWeight,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    )

    /** Rótulo de chips/pílulas: Jakarta 13/18. */
    val chipLabel: TextStyle = TextStyle(
        fontFamily = LexiFonts.Ui,
        fontWeight = LabelEmphasisWeight,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    )

    /** Métricas, versões, IPA e códigos: JetBrains Mono 12/16. */
    val mono: TextStyle = TextStyle(
        fontFamily = LexiFonts.Mono,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
}

/** `MaterialTheme.typography.chatBody` — ver [LexiTextStyles.chatBody]. */
val Typography.chatBody: TextStyle get() = LexiTextStyles.chatBody

/** `MaterialTheme.typography.chatMeta` — ver [LexiTextStyles.chatMeta]. */
val Typography.chatMeta: TextStyle get() = LexiTextStyles.chatMeta

/** `MaterialTheme.typography.chipLabel` — ver [LexiTextStyles.chipLabel]. */
val Typography.chipLabel: TextStyle get() = LexiTextStyles.chipLabel
