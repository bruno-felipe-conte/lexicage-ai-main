package com.example.ui.ux

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Preferências sensoriais e de acessibilidade do usuário (RF-94 / E43).
 * - [reducedMotionOverride]: `null` segue o sistema (`ANIMATOR_DURATION_SCALE == 0f`); `true`/`false` força localmente.
 * - [hapticsEnabled]: habilita feedback tátil complementar (nunca usado como canal exclusivo).
 */
@Immutable
data class UxSensoryPrefs(
    val reducedMotionOverride: Boolean? = null,
    val hapticsEnabled: Boolean = true
)

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalLexiHapticsEnabled = staticCompositionLocalOf { true }

fun isSystemReducedMotion(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1.0f
    ) == 0f
}.getOrDefault(false)

fun resolveReducedMotion(systemReduced: Boolean, userOverride: Boolean?): Boolean =
    userOverride ?: systemReduced

/**
 * A10: estado reativo de "remover animações" do sistema. Registra um `ContentObserver` em
 * `ANIMATOR_DURATION_SCALE`, então mudar a opção com o app aberto reflete sem recriar a Activity.
 */
@androidx.compose.runtime.Composable
fun rememberSystemReducedMotion(context: Context): androidx.compose.runtime.State<Boolean> {
    val state = androidx.compose.runtime.remember(context) {
        androidx.compose.runtime.mutableStateOf(isSystemReducedMotion(context))
    }
    androidx.compose.runtime.DisposableEffect(context) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                state.value = isSystemReducedMotion(context)
            }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer
            )
        }.isSuccess
        onDispose {
            if (registered) runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }
    return state
}

/**
 * Repositório leve em SharedPreferences para preferências de Reduced Motion e Haptics.
 */
class UxSensoryPrefsRepository(context: Context) {

    private val prefs = AppErrorReporter.runCatchingReported(
        domain = ErrorDomain.STORAGE_SECURITY,
        code = "ERR-SENSORY-PREFS-OPEN",
        operation = "UxSensoryPrefsRepository.init",
        severity = ErrorSeverity.WARN
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }.getOrNull()

    private val _state = MutableStateFlow(readPrefs())
    val state: StateFlow<UxSensoryPrefs> = _state.asStateFlow()

    fun setReducedMotionOverride(override: Boolean?) {
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-SENSORY-PREFS-WRITE",
            operation = "UxSensoryPrefsRepository.setReducedMotionOverride",
            severity = ErrorSeverity.WARN
        ) {
            val editor = prefs?.edit() ?: return@runCatchingReported
            when (override) {
                null -> editor.remove(KEY_REDUCED_MOTION_OVERRIDE)
                true -> editor.putInt(KEY_REDUCED_MOTION_OVERRIDE, 1)
                false -> editor.putInt(KEY_REDUCED_MOTION_OVERRIDE, 0)
            }
            editor.apply()
        }
        _state.value = readPrefs()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-SENSORY-PREFS-WRITE",
            operation = "UxSensoryPrefsRepository.setHapticsEnabled",
            severity = ErrorSeverity.WARN
        ) {
            prefs?.edit()?.putBoolean(KEY_HAPTICS_ENABLED, enabled)?.apply()
        }
        _state.value = readPrefs()
    }

    fun clear() {
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-SENSORY-PREFS-CLEAR",
            operation = "UxSensoryPrefsRepository.clear",
            severity = ErrorSeverity.WARN
        ) {
            prefs?.edit()?.clear()?.apply()
        }
        _state.value = UxSensoryPrefs()
    }

    private fun readPrefs(): UxSensoryPrefs {
        return AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-SENSORY-PREFS-READ",
            operation = "UxSensoryPrefsRepository.readPrefs",
            severity = ErrorSeverity.WARN
        ) {
            val p = prefs ?: return@runCatchingReported UxSensoryPrefs()
            val override = when (p.getInt(KEY_REDUCED_MOTION_OVERRIDE, -1)) {
                1 -> true
                0 -> false
                else -> null
            }
            val haptics = p.getBoolean(KEY_HAPTICS_ENABLED, true)
            UxSensoryPrefs(
                reducedMotionOverride = override,
                hapticsEnabled = haptics
            )
        }.getOrDefault(UxSensoryPrefs())
    }

    companion object {
        private const val PREFS_NAME = "lexicage_ux_sensory_prefs"
        private const val KEY_REDUCED_MOTION_OVERRIDE = "reduced_motion_override"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
    }
}
