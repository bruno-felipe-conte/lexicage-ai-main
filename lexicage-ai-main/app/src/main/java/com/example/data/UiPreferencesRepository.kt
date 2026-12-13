package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.model.ThemeConfig

@Immutable
enum class NavStyle {
    DOCK,
    DRAWER
}

@Immutable
enum class DrawerPluginsLayout {
    EXPANDABLE_DRAWER,
    HORIZONTAL_SCROLL,
    VERTICAL_SCROLL
}

/**
 * Modo exclusivo da aba de prática escrita (E49 / RF-121).
 * Padrão em primeira instalação: TYPED.
 */
@Immutable
enum class WritingPracticeMode {
    TYPED,
    HANDWRITING
}

/**
 * Slot E51: Dimensão configurável do tabuleiro do Tetris de Vocabulário em Aparência.
 */
@Immutable
enum class TetrisBoardSize(val cols: Int, val rows: Int) {
    COMPACT_8X6(8, 6),
    STANDARD_8X8(8, 8),
    WIDE_8X12(8, 12)
}

/**
 * Slot E51: Estilo de fundo do tabuleiro do Tetris de Vocabulário.
 */
@Immutable
enum class TetrisBackgroundStyle {
    DARK_GAMEBOY,
    FOLLOW_THEME,
    TRANSLUCENT_CHAT
}

/**
 * Persistência independente das preferências visuais da interface (AppLanguage, ThemeConfig, NavStyle e Drawer).
 * Mantém o idioma da UI 100% desacoplado do idioma de aprendizagem (targetLanguage) das sessões.
 */
object UiPreferencesRepository {

    private const val PREFS_NAME = "lexicage_ui_prefs"
    private const val KEY_UI_LANGUAGE = "ui_language"
    private const val KEY_THEME_JSON = "theme_json"
    private const val KEY_DRAWER_COLLAPSED = "drawer_collapsed"
    private const val KEY_NAV_STYLE = "nav_style"
    private const val KEY_DRAWER_PLUGINS_LAYOUT = "drawer_plugins_layout"
    private const val KEY_WRITING_PRACTICE_MODE = "writing_practice_mode"
    private const val KEY_TETRIS_BOARD_SIZE = "tetris_board_size"
    private const val KEY_TETRIS_BG_STYLE = "tetris_bg_style"
    private const val KEY_TETRIS_FADE_ENABLED = "tetris_fade_enabled"
    private const val KEY_TETRIS_LIQUID_GRAVITY_ENABLED = "tetris_liquid_gravity_enabled"
    private const val KEY_AUDIO_WORD_HIGHLIGHT_ENABLED = "audio_word_highlight_enabled"
    private const val KEY_WRITING_MODE_TIP_DISMISSED = "writing_mode_tip_dismissed"
    private const val KEY_WRITING_MODE_TIP_LAST_DAY = "writing_mode_tip_last_day"

    fun loadLanguage(context: Context): AppLanguage {
        return AppLanguage.PT
    }

    fun saveLanguage(context: Context, language: AppLanguage) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_UI_LANGUAGE, AppLanguage.PT.name)
                .apply()
        }
    }

    fun loadTheme(context: Context): ThemeConfig {
        val json = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_THEME_JSON, null)
        }.getOrNull()
        if (json.isNullOrBlank()) return ThemeConfig.Default
        return runCatching { ThemeConfig.fromJson(json) }.getOrDefault(ThemeConfig.Default)
    }

    fun saveTheme(context: Context, theme: ThemeConfig) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_JSON, theme.rawJson)
                .apply()
        }
    }

    fun loadDrawerCollapsed(context: Context): Boolean {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_DRAWER_COLLAPSED, false)
        }.getOrDefault(false)
    }

    fun saveDrawerCollapsed(context: Context, collapsed: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DRAWER_COLLAPSED, collapsed)
                .apply()
        }
    }

    fun loadNavStyle(context: Context): NavStyle {
        val raw = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_NAV_STYLE, null)
        }.getOrNull() ?: return NavStyle.DRAWER
        return runCatching { NavStyle.valueOf(raw) }.getOrDefault(NavStyle.DRAWER)
    }

    fun saveNavStyle(context: Context, style: NavStyle) {
        saveEnum(context, KEY_NAV_STYLE, style)
    }

    fun loadDrawerPluginsLayout(context: Context): DrawerPluginsLayout =
        loadEnum(context, KEY_DRAWER_PLUGINS_LAYOUT, DrawerPluginsLayout.EXPANDABLE_DRAWER)

    fun saveDrawerPluginsLayout(context: Context, layout: DrawerPluginsLayout) {
        saveEnum(context, KEY_DRAWER_PLUGINS_LAYOUT, layout)
    }

    fun loadWritingPracticeMode(context: Context): WritingPracticeMode =
        loadEnum(context, KEY_WRITING_PRACTICE_MODE, WritingPracticeMode.TYPED)

    fun saveWritingPracticeMode(context: Context, mode: WritingPracticeMode) {
        saveEnum(context, KEY_WRITING_PRACTICE_MODE, mode)
    }

    fun loadTetrisBoardSize(context: Context): TetrisBoardSize =
        loadEnum(context, KEY_TETRIS_BOARD_SIZE, TetrisBoardSize.STANDARD_8X8)

    fun saveTetrisBoardSize(context: Context, size: TetrisBoardSize) {
        saveEnum(context, KEY_TETRIS_BOARD_SIZE, size)
    }

    fun loadTetrisBackgroundStyle(context: Context): TetrisBackgroundStyle =
        loadEnum(context, KEY_TETRIS_BG_STYLE, TetrisBackgroundStyle.DARK_GAMEBOY)

    fun saveTetrisBackgroundStyle(context: Context, style: TetrisBackgroundStyle) {
        saveEnum(context, KEY_TETRIS_BG_STYLE, style)
    }

    fun loadTetrisFadeEnabled(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TETRIS_FADE_ENABLED, false)
    }.getOrDefault(false)

    fun saveTetrisFadeEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_TETRIS_FADE_ENABLED, enabled)
                .apply()
        }
    }

    fun loadTetrisLiquidGravityEnabled(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TETRIS_LIQUID_GRAVITY_ENABLED, true)
    }.getOrDefault(true)

    fun saveTetrisLiquidGravityEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_TETRIS_LIQUID_GRAVITY_ENABLED, enabled)
                .apply()
        }
    }

    fun loadAudioWordHighlightEnabled(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUDIO_WORD_HIGHLIGHT_ENABLED, true)
    }.getOrDefault(true)

    fun saveAudioWordHighlightEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AUDIO_WORD_HIGHLIGHT_ENABLED, enabled)
                .apply()
        }
    }

    fun shouldShowWritingModeTip(
        context: Context,
        todayEpochDay: Long = System.currentTimeMillis() / 86_400_000L
    ): Boolean = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_WRITING_MODE_TIP_DISMISSED, false)) return@runCatching false
        val lastDay = prefs.getLong(KEY_WRITING_MODE_TIP_LAST_DAY, -1L)
        lastDay != todayEpochDay
    }.getOrDefault(false)

    fun markWritingModeTipShown(
        context: Context,
        todayEpochDay: Long = System.currentTimeMillis() / 86_400_000L
    ) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_WRITING_MODE_TIP_LAST_DAY, todayEpochDay)
                .apply()
        }
    }

    fun dismissWritingModeTipPermanently(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_WRITING_MODE_TIP_DISMISSED, true)
                .apply()
        }
    }

    private inline fun <reified T : Enum<T>> loadEnum(context: Context, key: String, default: T): T {
        val raw = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(key, null)
        }.getOrNull() ?: return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private fun <T : Enum<T>> saveEnum(context: Context, key: String, value: T) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(key, value.name)
                .apply()
        }
    }
}

