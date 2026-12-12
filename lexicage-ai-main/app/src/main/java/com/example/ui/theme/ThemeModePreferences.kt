package com.example.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import com.example.model.ThemeConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Estado do modo de tema (Ajustes > Aparência > Tema).
 *
 * @property followSystem `true` = "Seguir sistema": usa [lightThemeJson] com o sistema claro e
 *   [darkThemeJson] com o sistema escuro. `false` (padrão) = o tema escolhido é sempre respeitado.
 * @property lightThemeJson JSON do tema claro escolhido (`null` = Cupertino Pure).
 * @property darkThemeJson JSON do tema escuro escolhido (`null` = Midnight Obsidian).
 */
@Immutable
data class ThemeModeState(
    val followSystem: Boolean = false,
    val lightThemeJson: String? = null,
    val darkThemeJson: String? = null
) {
    /** Tema efetivo para a polaridade [systemInDarkTheme] quando [followSystem] está ativo. */
    fun resolve(systemInDarkTheme: Boolean): ThemeConfig =
        ThemeConfig.resolveFollowSystem(lightThemeJson, darkThemeJson, systemInDarkTheme)

    /** Tema claro escolhido (ou o padrão Cupertino Pure). */
    val lightTheme: ThemeConfig get() = resolve(systemInDarkTheme = false)

    /** Tema escuro escolhido (ou o padrão Midnight Obsidian). */
    val darkTheme: ThemeConfig get() = resolve(systemInDarkTheme = true)

    /** Registra [theme] como a escolha da sua polaridade (claro ou escuro). */
    fun withThemeForPolarity(theme: ThemeConfig): ThemeModeState =
        if (theme.isDark) copy(darkThemeJson = theme.rawJson) else copy(lightThemeJson = theme.rawJson)
}

/**
 * Persistência do modo "Seguir sistema" e das escolhas de tema claro/escuro.
 *
 * Usa o mesmo arquivo de preferências visuais (`lexicage_ui_prefs`); o tema "fixo" continua em
 * `UiPreferencesRepository` (chave `theme_json`), intocado. Como [com.example.ui.ajustes.UiDensityPreferences],
 * o estado é escopado à instância de [SharedPreferences] (um novo `Application` — ex.: testes
 * Robolectric — relê o disco) e mudanças externas são refletidas por listener.
 */
object ThemeModePreferences {

    internal const val PREFS_NAME = "lexicage_ui_prefs"
    internal const val KEY_FOLLOW_SYSTEM = "theme_follow_system"
    internal const val KEY_LIGHT_THEME_JSON = "theme_follow_system_light_json"
    internal const val KEY_DARK_THEME_JSON = "theme_follow_system_dark_json"

    private val TRACKED_KEYS = setOf(KEY_FOLLOW_SYSTEM, KEY_LIGHT_THEME_JSON, KEY_DARK_THEME_JSON)

    private class Holder(val prefs: SharedPreferences) {
        val state = MutableStateFlow(ThemeModePreferences.read(prefs))

        /** Referência forte: SharedPreferences guarda listeners por referência fraca. */
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == null || key in ThemeModePreferences.TRACKED_KEYS) {
                state.value = ThemeModePreferences.read(changed)
            }
        }
    }

    @Volatile
    private var holder: Holder? = null

    private fun read(prefs: SharedPreferences): ThemeModeState = runCatching {
        ThemeModeState(
            followSystem = prefs.getBoolean(KEY_FOLLOW_SYSTEM, false),
            lightThemeJson = prefs.getString(KEY_LIGHT_THEME_JSON, null)?.takeIf { it.isNotBlank() },
            darkThemeJson = prefs.getString(KEY_DARK_THEME_JSON, null)?.takeIf { it.isNotBlank() }
        )
    }.getOrDefault(ThemeModeState())

    private fun holderFor(context: Context): Holder? {
        val prefs = runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull() ?: return null
        holder?.let { if (it.prefs === prefs) return it }
        synchronized(this) {
            val current = holder
            if (current != null && current.prefs === prefs) return current
            current?.let { old ->
                runCatching { old.prefs.unregisterOnSharedPreferenceChangeListener(old.listener) }
            }
            val created = Holder(prefs)
            runCatching { prefs.registerOnSharedPreferenceChangeListener(created.listener) }
            holder = created
            return created
        }
    }

    /** Lê o estado persistido (síncrono) e sincroniza o fluxo observado. */
    fun load(context: Context): ThemeModeState {
        val h = holderFor(context) ?: return ThemeModeState()
        val value = read(h.prefs)
        h.state.value = value
        return value
    }

    /** Fluxo observável, escopado às preferências de [context]. */
    fun observe(context: Context): StateFlow<ThemeModeState> {
        val h = holderFor(context) ?: return MutableStateFlow(ThemeModeState()).asStateFlow()
        return h.state.asStateFlow()
    }

    /** Liga/desliga "Seguir sistema". */
    fun setFollowSystem(context: Context, enabled: Boolean) {
        val h = holderFor(context) ?: return
        save(h, h.state.value.copy(followSystem = enabled))
    }

    /** Registra [theme] como a escolha da sua polaridade (claro ou escuro) para "Seguir sistema". */
    fun rememberThemeForPolarity(context: Context, theme: ThemeConfig) {
        val h = holderFor(context) ?: return
        save(h, h.state.value.withThemeForPolarity(theme))
    }

    /** Descarta o estado em memória (testes): a próxima leitura volta ao disco. */
    @VisibleForTesting
    fun resetForTests() {
        synchronized(this) {
            holder?.let { old ->
                runCatching { old.prefs.unregisterOnSharedPreferenceChangeListener(old.listener) }
            }
            holder = null
        }
    }

    private fun save(h: Holder, value: ThemeModeState) {
        h.state.value = value
        runCatching {
            h.prefs.edit()
                .putBoolean(KEY_FOLLOW_SYSTEM, value.followSystem)
                .putString(KEY_LIGHT_THEME_JSON, value.lightThemeJson)
                .putString(KEY_DARK_THEME_JSON, value.darkThemeJson)
                .apply()
        }
    }
}

/**
 * Polaridade atual do sistema (claro/escuro), publicada pela raiz `MyApplicationTheme` a partir
 * de `isSystemInDarkTheme()` e lida pelo `BaseViewModel` para o modo "Seguir sistema".
 */
object SystemDarkThemeState {

    private val state = MutableStateFlow(false)

    val isDark: StateFlow<Boolean> = state.asStateFlow()

    /** Semeia o valor a partir da configuração atual (antes do 1º frame da raiz do tema). */
    fun initFrom(context: Context) {
        val uiMode = runCatching { context.resources.configuration.uiMode }.getOrDefault(0)
        state.value = (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    fun update(systemInDarkTheme: Boolean) {
        state.value = systemInDarkTheme
    }
}
