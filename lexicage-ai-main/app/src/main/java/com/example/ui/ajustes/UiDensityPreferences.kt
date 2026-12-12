package com.example.ui.ajustes

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import com.example.ui.theme.LexiDensity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Preferência de densidade da interface (Aparência > Densidade: Compacto / Confortável).
 *
 * Persiste no mesmo arquivo de preferências visuais do app (`lexicage_ui_prefs`, usado por
 * [com.example.data.UiPreferencesRepository]) sob a chave [KEY_UI_DENSITY]. Exposta como
 * [StateFlow] para que a raiz do app aplique em `MyApplicationTheme(density = ...)` sem
 * reiniciar a Activity.
 *
 * O estado é escopado à instância de [SharedPreferences] (não é um cache one-shot de processo):
 * - uma nova instância de preferências (ex.: novo `Application` em testes Robolectric) cria um
 *   novo estado lido do disco, então um `Compact` salvo num teste não vaza para os seguintes;
 * - [load] relê o disco e sincroniza o fluxo;
 * - mudanças externas na chave (ou `clear()`) são refletidas via listener;
 * - [resetForTests] descarta o estado em memória.
 */
object UiDensityPreferences {

    /** Mesmo arquivo de [com.example.data.UiPreferencesRepository]. */
    internal const val PREFS_NAME = "lexicage_ui_prefs"
    internal const val KEY_UI_DENSITY = "ui_density"

    /** Estado vinculado a uma instância de [SharedPreferences]. */
    private class Holder(val prefs: SharedPreferences) {
        val state = MutableStateFlow(UiDensityPreferences.parse(prefs.getString(KEY_UI_DENSITY, null)))

        /** Referência forte: SharedPreferences guarda listeners por referência fraca. */
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == null || key == KEY_UI_DENSITY) {
                state.value = UiDensityPreferences.parse(runCatching { changed.getString(KEY_UI_DENSITY, null) }.getOrNull())
            }
        }
    }

    @Volatile
    private var holder: Holder? = null

    /** Converte o valor persistido; ausente/inválido = [LexiDensity.Comfortable] (padrão). */
    fun parse(raw: String?): LexiDensity =
        LexiDensity.entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
            ?: LexiDensity.Comfortable

    private fun prefsOf(context: Context): SharedPreferences? = runCatching {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }.getOrNull()

    /** Estado da instância de preferências atual; recria (relendo o disco) se a instância mudou. */
    private fun holderFor(context: Context): Holder? {
        val prefs = prefsOf(context) ?: return null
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

    /** Lê a densidade persistida (síncrono, SharedPreferences) e sincroniza o fluxo observado. */
    fun load(context: Context): LexiDensity {
        val h = holderFor(context) ?: return LexiDensity.Comfortable
        val density = parse(runCatching { h.prefs.getString(KEY_UI_DENSITY, null) }.getOrNull())
        h.state.value = density
        return density
    }

    /** Persiste e publica a nova densidade. */
    fun save(context: Context, density: LexiDensity) {
        val h = holderFor(context) ?: return
        runCatching {
            h.prefs.edit().putString(KEY_UI_DENSITY, density.name).apply()
        }
        h.state.value = density
    }

    /** Fluxo observável da densidade atual, escopado às preferências de [context]. */
    fun observe(context: Context): StateFlow<LexiDensity> {
        val h = holderFor(context) ?: return MutableStateFlow(LexiDensity.Comfortable).asStateFlow()
        return h.state.asStateFlow()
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
}
