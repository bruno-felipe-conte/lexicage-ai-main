package com.example.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import java.util.concurrent.TimeUnit

/**
 * D3 (relatório 2026-12-12): política única para downloads grandes (GGUF até ~1,5 GB, vozes Piper).
 *
 * Padrão: só em rede **não medida** (Wi-Fi) e com armazenamento não crítico; o usuário pode liberar
 * dados móveis em Ajustes › IA › Nativo Offline. Backoff exponencial explícito (30 s base) em falhas.
 */
object DownloadNetworkPolicy {
    private const val PREFS_NAME = "lexicage_ui_prefs"
    private const val KEY_ALLOW_METERED = "allow_metered_downloads"
    const val BACKOFF_INITIAL_SECONDS = 30L

    fun isMeteredAllowed(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ALLOW_METERED, false)

    fun setMeteredAllowed(context: Context, allowed: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ALLOW_METERED, allowed)
            .apply()
    }

    fun requiredNetworkType(allowMetered: Boolean): NetworkType =
        if (allowMetered) NetworkType.CONNECTED else NetworkType.UNMETERED

    fun constraints(context: Context): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(requiredNetworkType(isMeteredAllowed(context)))
            .setRequiresStorageNotLow(true)
            .build()

    fun <B : OneTimeWorkRequest.Builder> B.withDownloadBackoff(): B = apply {
        setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_INITIAL_SECONDS, TimeUnit.SECONDS)
    }
}
