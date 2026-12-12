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
    val border: Color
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
                border = parseHex(colorsObj.optString("border", "#E7E5E4"), Color(0xFFE7E5E4))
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

        // Legados para compatibilidade
        val VANILLA_READER_JSON = PARCHMENT_AMBER_LIGHT_JSON
        val APPLE_LIGHT_JSON = CUPERTINO_PURE_LIGHT_JSON

        val Default = fromJson(CUPERTINO_PURE_LIGHT_JSON)
    }
}
