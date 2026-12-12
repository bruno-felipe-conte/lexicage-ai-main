package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

@Immutable
data class ThemeColors(
    val background: Color,
    val surface: Color,
    val card: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val border: Color,
    /**
     * Camada intermediária opcional (entre `card` e `border`). Quando não definida no JSON
     * (`Color.Unspecified`), o tema Material usa `card` — comportamento idêntico ao dos 6 temas originais.
     */
    val surfaceVariant: Color = Color.Unspecified,
    /**
     * Cor de erro opcional do tema. Quando não definida (`Color.Unspecified`), usa o erro neutro
     * padrão por polaridade (ver `ui/theme/Theme.kt`).
     */
    val error: Color = Color.Unspecified
)

@Immutable
data class ThemeTypography(
    val readingFont: String,
    val uiFont: String,
    val monoFont: String
)

@Immutable
data class ThemeConfig(
    val themeName: String,
    val colors: ThemeColors,
    val typography: ThemeTypography,
    val rawJson: String
) {
    val isDark: Boolean
        get() = themeName.contains("Dark", ignoreCase = true) ||
                themeName.contains("Midnight", ignoreCase = true) ||
                themeName.contains("Floresta", ignoreCase = true) ||
                (colors.background.red * 0.299f + colors.background.green * 0.587f + colors.background.blue * 0.114f < 0.5f)
    companion object {
        private fun parseHex(hex: String, fallback: Color): Color {
            return try {
                val cleanHex = hex.trim().removePrefix("#")
                if (cleanHex.length == 6) {
                    val colorInt = cleanHex.toLong(16) or 0x00000000FF000000L
                    Color(colorInt)
                } else if (cleanHex.length == 8) {
                    Color(cleanHex.toLong(16))
                } else {
                    fallback
                }
            } catch (e: Exception) {
                fallback
            }
        }

        fun fromJson(jsonStr: String): ThemeConfig {
            val json = JSONObject(jsonStr)
            val name = json.optString("themeName", "Custom Theme")
            val colorsObj = json.getJSONObject("colors")
            val typoObj = json.optJSONObject("typography") ?: JSONObject()

            val colors = ThemeColors(
                background = parseHex(colorsObj.optString("background", "#FDFBF7"), Color(0xFFFDFBF7)),
                surface = parseHex(colorsObj.optString("surface", "#F4F1EA"), Color(0xFFF4F1EA)),
                card = parseHex(colorsObj.optString("card", "#FFFFFF"), Color(0xFFFFFFFF)),
                textPrimary = parseHex(colorsObj.optString("textPrimary", "#1C1917"), Color(0xFF1C1917)),
                textSecondary = parseHex(colorsObj.optString("textSecondary", "#57534E"), Color(0xFF57534E)),
                accent = parseHex(colorsObj.optString("accent", "#B45309"), Color(0xFFB45309)),
                accentSoft = parseHex(colorsObj.optString("accentSoft", "#FEF3C7"), Color(0xFFFEF3C7)),
                success = parseHex(colorsObj.optString("success", "#15803D"), Color(0xFF15803D)),
                successSoft = parseHex(colorsObj.optString("successSoft", "#DCFCE7"), Color(0xFFDCFCE7)),
                warning = parseHex(colorsObj.optString("warning", "#D97706"), Color(0xFFD97706)),
                warningSoft = parseHex(colorsObj.optString("warningSoft", "#FFEDD5"), Color(0xFFFFEDD5)),
                border = parseHex(colorsObj.optString("border", "#E7E5E4"), Color(0xFFE7E5E4)),
                surfaceVariant = parseHex(colorsObj.optString("surfaceVariant", ""), Color.Unspecified),
                error = parseHex(colorsObj.optString("error", ""), Color.Unspecified)
            )

            val typography = ThemeTypography(
                readingFont = typoObj.optString("readingFont", "'Lora', Georgia, serif"),
                uiFont = typoObj.optString("uiFont", "'Plus Jakarta Sans', system-ui, sans-serif"),
                monoFont = typoObj.optString("monoFont", "'JetBrains Mono', monospace")
            )

            return ThemeConfig(name, colors, typography, jsonStr)
        }

        val CUPERTINO_PURE_LIGHT_JSON = """{
  "themeName": "Cupertino Pure",
  "colors": {
    "background": "#FFFFFF",
    "surface": "#F5F5F7",
    "card": "#FFFFFF",
    "textPrimary": "#1D1D1F",
    "textSecondary": "#5E5E63",
    "accent": "#005BBF",
    "accentSoft": "#E1F0FF",
    "success": "#147A38",
    "successSoft": "#EAF7EE",
    "warning": "#A84B00",
    "warningSoft": "#FFF4E5",
    "border": "#E5E5EA"
  },
  "typography": {
    "readingFont": "'Lora', Georgia, serif",
    "uiFont": "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
    "monoFont": "'JetBrains Mono', monospace"
  }
}"""

        val PARCHMENT_AMBER_LIGHT_JSON = """{
  "themeName": "Pergaminho & Âmbar",
  "colors": {
    "background": "#FCF9F3",
    "surface": "#F6F3ED",
    "card": "#FFFFFF",
    "textPrimary": "#1C1C18",
    "textSecondary": "#564338",
    "accent": "#A34A08",
    "accentSoft": "#FEF3C7",
    "success": "#225C42",
    "successSoft": "#E2F1E8",
    "warning": "#A34A08",
    "warningSoft": "#FDECD8",
    "border": "#E6DDD0"
  },
  "typography": {
    "readingFont": "'Lora', Georgia, serif",
    "uiFont": "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
    "monoFont": "'JetBrains Mono', monospace"
  }
}"""

        val NORDIC_SAGE_LIGHT_JSON = """{
  "themeName": "Sálvia Nórdico",
  "colors": {
    "background": "#F2F6F4",
    "surface": "#E3ECE7",
    "card": "#FFFFFF",
    "textPrimary": "#1F2923",
    "textSecondary": "#4A5B52",
    "accent": "#2F5946",
    "accentSoft": "#DFECE6",
    "success": "#225C42",
    "successSoft": "#E0EFE6",
    "warning": "#9A4D08",
    "warningSoft": "#FDECD8",
    "border": "#D4DFD9"
  },
  "typography": {
    "readingFont": "'Lora', Georgia, serif",
    "uiFont": "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
    "monoFont": "'JetBrains Mono', monospace"
  }
}"""

        val ESPRESSO_DARK_JSON = """{
  "themeName": "Espresso Dark",
  "colors": {
    "background": "#140F0C",
    "surface": "#1F1814",
    "card": "#2A211C",
    "textPrimary": "#F4EBE4",
    "textSecondary": "#C7B9B0",
    "accent": "#F59E0B",
    "accentSoft": "#3D2B05",
    "success": "#34D399",
    "successSoft": "#064E3B",
    "warning": "#F59E0B",
    "warningSoft": "#451A03",
    "border": "#3D3029"
  },
  "typography": {
    "readingFont": "'Lora', Georgia, serif",
    "uiFont": "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
    "monoFont": "'JetBrains Mono', monospace"
  }
}"""

        val MIDNIGHT_OBSIDIAN_DARK_JSON = """{
  "themeName": "Midnight Obsidian",
  "colors": {
    "background": "#0A0D14",
    "surface": "#101726",
    "card": "#182238",
    "textPrimary": "#FFFFFF",
    "textSecondary": "#94A3B8",
    "accent": "#38BDF8",
    "accentSoft": "#0C2D48",
    "success": "#38BDF8",
    "successSoft": "#083344",
    "warning": "#F59E0B",
    "warningSoft": "#451A03",
    "border": "#1E293B"
  },
  "typography": {
    "readingFont": "'Lora', Georgia, serif",
    "uiFont": "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
    "monoFont": "'JetBrains Mono', monospace"
  }
}"""

        val NORDIC_FOREST_DARK_JSON = """{
  "themeName": "Floresta Nórdica",
  "colors": {
    "background": "#0D1813",
    "surface": "#14231C",
    "card": "#1A2F26",
    "textPrimary": "#E1EEE7",
    "textSecondary": "#85A596",
    "accent": "#4ADE80",
    "accentSoft": "#133826",
    "success": "#6EE7B7",
    "successSoft": "#064E3B",
    "warning": "#FBBF24",
    "warningSoft": "#451A03",
    "border": "#294437"
  },
  "typography": {
    "readingFont": "'Lora', Georgia, serif",
    "uiFont": "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
    "monoFont": "'JetBrains Mono', monospace"
  }
}"""

        /**
         * 7º tema oficial (escuro): "Agent Dark", neutro e denso no estilo Antigravity,
         * com um único acento azul e bordas finas. Define também `surfaceVariant` e `error`.
         */
        val AGENT_DARK_JSON = """{
  "themeName": "Agent Dark",
  "colors": {
    "background": "#0B0C0F",
    "surface": "#121317",
    "card": "#17181D",
    "surfaceVariant": "#1E2026",
    "textPrimary": "#E8EAED",
    "textSecondary": "#9AA0A6",
    "accent": "#8AB4F8",
    "accentSoft": "#1A2A44",
    "success": "#81C995",
    "successSoft": "#13291C",
    "warning": "#FDD663",
    "warningSoft": "#3A2E0A",
    "error": "#F28B82",
    "border": "#2A2C33"
  },
  "typography": {
    "readingFont": "'Lora', Georgia, serif",
    "uiFont": "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
    "monoFont": "'JetBrains Mono', monospace"
  }
}"""

        // Legados para compatibilidade
        val VANILLA_READER_JSON = PARCHMENT_AMBER_LIGHT_JSON
        val APPLE_LIGHT_JSON = CUPERTINO_PURE_LIGHT_JSON

        val Default = fromJson(CUPERTINO_PURE_LIGHT_JSON)

        /** JSON dos 7 temas oficiais, na ordem exibida no seletor de tema (3 claros + 4 escuros). */
        val OFFICIAL_THEME_JSONS: List<String>
            get() = listOf(
                CUPERTINO_PURE_LIGHT_JSON,
                PARCHMENT_AMBER_LIGHT_JSON,
                NORDIC_SAGE_LIGHT_JSON,
                ESPRESSO_DARK_JSON,
                MIDNIGHT_OBSIDIAN_DARK_JSON,
                NORDIC_FOREST_DARK_JSON,
                AGENT_DARK_JSON
            )

        /**
         * Par claro/escuro de cada tema oficial, usado pelo modo "Seguir sistema":
         * quando a polaridade do sistema difere da do tema escolhido, troca pelo par.
         */
        private fun systemCounterpartJson(themeName: String, wantDark: Boolean): String = when (themeName) {
            "Cupertino Pure" -> AGENT_DARK_JSON
            "Pergaminho & Âmbar" -> ESPRESSO_DARK_JSON
            "Sálvia Nórdico" -> NORDIC_FOREST_DARK_JSON
            "Espresso Dark" -> PARCHMENT_AMBER_LIGHT_JSON
            "Midnight Obsidian" -> CUPERTINO_PURE_LIGHT_JSON
            "Floresta Nórdica" -> NORDIC_SAGE_LIGHT_JSON
            "Agent Dark" -> CUPERTINO_PURE_LIGHT_JSON
            else -> if (wantDark) AGENT_DARK_JSON else CUPERTINO_PURE_LIGHT_JSON
        }

        /** Tema claro padrão do modo "Seguir sistema" quando o usuário ainda não escolheu um. */
        const val DEFAULT_FOLLOW_SYSTEM_LIGHT_THEME_NAME = "Cupertino Pure"

        /** Tema escuro padrão do modo "Seguir sistema" quando o usuário ainda não escolheu um. */
        const val DEFAULT_FOLLOW_SYSTEM_DARK_THEME_NAME = "Midnight Obsidian"

        /** Um dos 7 temas oficiais pelo `themeName`, ou `null` se não for oficial. */
        fun officialThemeByName(themeName: String?): ThemeConfig? {
            val wanted = themeName?.trim().orEmpty()
            if (wanted.isEmpty()) return null
            return OFFICIAL_THEME_JSONS
                .asSequence()
                .map { fromJson(it) }
                .firstOrNull { it.themeName == wanted }
        }

        /**
         * Modo "Seguir sistema" com escolhas explícitas do usuário: devolve o tema claro escolhido
         * quando o sistema está claro e o escuro escolhido quando o sistema está escuro.
         *
         * [lightThemeJson]/[darkThemeJson] são os JSONs persistidos (podem ser temas personalizados);
         * ausentes, inválidos ou de polaridade errada caem nos padrões Cupertino Pure / Midnight Obsidian.
         */
        fun resolveFollowSystem(
            lightThemeJson: String?,
            darkThemeJson: String?,
            systemInDarkTheme: Boolean
        ): ThemeConfig {
            val rawJson = if (systemInDarkTheme) darkThemeJson else lightThemeJson
            val parsed = rawJson
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { fromJson(it) }.getOrNull() }
                ?.takeIf { it.isDark == systemInDarkTheme }
            if (parsed != null) return parsed
            val fallbackName = if (systemInDarkTheme) {
                DEFAULT_FOLLOW_SYSTEM_DARK_THEME_NAME
            } else {
                DEFAULT_FOLLOW_SYSTEM_LIGHT_THEME_NAME
            }
            return officialThemeByName(fallbackName)
                ?: fromJson(if (systemInDarkTheme) MIDNIGHT_OBSIDIAN_DARK_JSON else CUPERTINO_PURE_LIGHT_JSON)
        }

        internal fun counterpartFor(theme: ThemeConfig, systemInDarkTheme: Boolean): ThemeConfig {
            if (theme.isDark == systemInDarkTheme) return theme
            val counterpart = fromJson(systemCounterpartJson(theme.themeName, systemInDarkTheme))
            // Garantia de polaridade mesmo para temas personalizados.
            return if (counterpart.isDark == systemInDarkTheme) counterpart
            else fromJson(if (systemInDarkTheme) AGENT_DARK_JSON else CUPERTINO_PURE_LIGHT_JSON)
        }
    }

    /**
     * Modo "Seguir sistema": devolve este tema se a polaridade já coincide com a do sistema,
     * senão o par oficial de polaridade oposta (ex.: Pergaminho ↔ Espresso, Cupertino ↔ Agent Dark).
     * Sem o modo ativo, o tema escolhido é sempre respeitado (os 7 temas mantêm a própria polaridade).
     */
    fun resolveForSystem(systemInDarkTheme: Boolean): ThemeConfig = counterpartFor(this, systemInDarkTheme)
}
