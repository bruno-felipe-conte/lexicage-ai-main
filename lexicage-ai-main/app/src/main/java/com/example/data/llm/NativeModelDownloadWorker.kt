package com.example.data.llm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters

/**
 * Worker resiliente em Foreground (`dataSync`) para download de modelos LiteRT-LM (ADR 0014 / BUR-08).
 *
 * Regra de segurança (STRIDE): `hfToken` NUNCA é gravado em [inputData] do WorkManager (SQLite
 * não criptografado); o token é lido em memória diretamente via [NativeLlmManager.hfToken]
 * (descriptografado por `SecretCipher`).
 */
class NativeModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val modelId = inputData.getString(KEY_MODEL_ID)?.trim().orEmpty()
        if (modelId.isBlank()) return Result.failure()

        val spec = NativeLlmModelSpec.findById(modelId) ?: return Result.failure()
        val overrideUrl = inputData.getString(KEY_OVERRIDE_URL)
        val overrideSha256 = inputData.getString(KEY_EXPECTED_SHA256)

        val notificationId = NOTIFICATION_BASE_ID + (modelId.hashCode() and 0x0FFF)
        runCatching {
            setForeground(createForegroundInfo(notificationId, spec.displayName, 0, "Preparando download..."))
        }

        val manager = NativeLlmManager.getInstance(applicationContext)
        val outcome = manager.executeDownloadSync(
            spec = spec,
            overrideUrl = overrideUrl,
            overrideExpectedSha256 = overrideSha256,
            onProgress = { percent, status ->
                setProgressAsync(
                    Data.Builder()
                        .putString(KEY_MODEL_ID, modelId)
                        .putInt(KEY_PROGRESS_PERCENT, percent)
                        .putString(KEY_STATUS_LABEL, status)
                        .build()
                )
                runCatching {
                    setForegroundAsync(createForegroundInfo(notificationId, spec.displayName, percent, status))
                }
            }
        )

        return when (outcome) {
            NativeLlmManager.DownloadOutcome.SUCCESS -> Result.success(
                Data.Builder()
                    .putString(KEY_MODEL_ID, modelId)
                    .putInt(KEY_PROGRESS_PERCENT, 100)
                    .build()
            )
            NativeLlmManager.DownloadOutcome.CANCELLED -> Result.failure(
                Data.Builder()
                    .putString(KEY_MODEL_ID, modelId)
                    .putString(KEY_ERROR_REASON, "cancelled")
                    .build()
            )
            NativeLlmManager.DownloadOutcome.RETRYABLE_FAILURE -> Result.retry()
            NativeLlmManager.DownloadOutcome.FATAL_FAILURE -> Result.failure(
                Data.Builder()
                    .putString(KEY_MODEL_ID, modelId)
                    .putString(KEY_ERROR_REASON, "failed")
                    .build()
            )
        }
    }

    private fun createForegroundInfo(
        notificationId: Int,
        modelName: String,
        progressPercent: Int,
        statusText: String
    ): ForegroundInfo {
        ensureNotificationChannel()
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Baixando $modelName")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent.coerceIn(0, 100), progressPercent <= 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Downloads de Modelos Offline",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Progresso do download de modelos LiteRT-LM (.litertlm)"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "lexicage_native_llm_downloads"
        const val KEY_MODEL_ID = "model_id"
        const val KEY_PROGRESS_PERCENT = "progress_percent"
        const val KEY_STATUS_LABEL = "status_label"
        const val KEY_ERROR_REASON = "error_reason"
        internal const val KEY_OVERRIDE_URL = "override_url"
        internal const val KEY_EXPECTED_SHA256 = "expected_sha256"
        private const val NOTIFICATION_BASE_ID = 42_000

        fun uniqueWorkName(modelId: String): String = "native_llm_download_$modelId"

        fun buildInputData(modelId: String): Data {
            // Nunca incluir hfToken no Data do WorkManager (STRIDE - ADR 0014)
            return Data.Builder()
                .putString(KEY_MODEL_ID, modelId)
                .build()
        }

        fun enqueue(context: Context, modelId: String): Boolean {
            return runCatching {
                // D3: Wi-Fi por padrão (UNMETERED) + armazenamento não crítico + backoff exponencial.
                val constraints = com.example.data.DownloadNetworkPolicy.constraints(context)
                val request = OneTimeWorkRequestBuilder<NativeModelDownloadWorker>()
                    .setInputData(buildInputData(modelId))
                    .setConstraints(constraints)
                    .setBackoffCriteria(
                        androidx.work.BackoffPolicy.EXPONENTIAL,
                        com.example.data.DownloadNetworkPolicy.BACKOFF_INITIAL_SECONDS,
                        java.util.concurrent.TimeUnit.SECONDS
                    )
                    .addTag(uniqueWorkName(modelId))
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(
                        uniqueWorkName(modelId),
                        ExistingWorkPolicy.KEEP,
                        request
                    )
                true
            }.getOrDefault(false)
        }

        fun cancel(context: Context, modelId: String) {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(uniqueWorkName(modelId))
            }
        }
    }
}
