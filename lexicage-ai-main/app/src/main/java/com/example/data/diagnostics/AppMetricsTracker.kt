package com.example.data.diagnostics

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

@Immutable
enum class MetricCategory(val labelPt: String) {
    LLM_CLOUD("LLM Nuvem"),
    LLM_NATIVE("LLM Local"),
    MODEL_LOAD("Carga Modelo"),
    OCR("OCR Caligrafia"),
    ENRICHER("Enriquecedor"),
    SYSTEM("Sistema")
}

@Immutable
data class AppMetricSample(
    val timestampIso: String,
    val category: MetricCategory,
    val operation: String,
    val durationMs: Long,
    val success: Boolean,
    val ttftMs: Long? = null,
    val tokensPerSec: Double? = null,
    val provider: String = "",
    val model: String = "",
    val detail: String = ""
)

@Immutable
data class MetricsSummarySnapshot(
    val totalSamples: Int = 0,
    val llmSamples: Int = 0,
    val avgLlmLatencyMs: Long = 0L,
    val maxLlmLatencyMs: Long = 0L,
    val avgTtftMs: Long = 0L,
    val lastTokensPerSec: Double? = null,
    val successRatePercent: Int = 100
)

/**
 * Coletor local de métricas de desempenho do LexiCage AI (E30 / v2.1.0).
 * Registra latência total, TTFT (tempo até 1º token), tok/s, carga de modelo e OCR
 * em arquivo JSONL rotativo (`filesDir/diagnostics/metrics_log.jsonl`), 0 migrations Room.
 */
object AppMetricsTracker {

    private const val TAG = "AppMetricsTracker"
    private const val MAX_SAMPLES = 200
    private const val METRICS_FILENAME = "metrics_log.jsonl"

    private val lock = Any()
    @OptIn(ExperimentalCoroutinesApi::class)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    @Volatile
    private var pendingPersistJob: Job? = null
    private val inMemory = CopyOnWriteArrayList<AppMetricSample>()
    private var logFile: File? = null

    private val _samples = MutableStateFlow<List<AppMetricSample>>(emptyList())
    val samples: StateFlow<List<AppMetricSample>> = _samples.asStateFlow()

    fun init(context: Context) {
        synchronized(lock) {
            val dir = File(context.applicationContext.filesDir, "diagnostics").apply {
                if (!exists()) mkdirs()
            }
            val file = File(dir, METRICS_FILENAME)
            logFile = file
            inMemory.clear()
            if (file.exists()) {
                try {
                    file.readLines()
                        .takeLast(MAX_SAMPLES)
                        .mapNotNull(::fromJsonLine)
                        .forEach { inMemory.add(it) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    runCatching { Log.w(TAG, "Falha ao carregar métricas locais", t) }
                }
            }
            _samples.value = inMemory.toList().reversed()
        }
    }

    fun record(
        category: MetricCategory,
        operation: String,
        durationMs: Long,
        success: Boolean,
        ttftMs: Long? = null,
        tokensPerSec: Double? = null,
        provider: String = "",
        model: String = "",
        detail: String = ""
    ) {
        val sample = AppMetricSample(
            timestampIso = Instant.now().toString(),
            category = category,
            operation = operation.take(80),
            durationMs = durationMs.coerceAtLeast(0L),
            success = success,
            ttftMs = ttftMs?.coerceAtLeast(0L),
            tokensPerSec = tokensPerSec?.takeIf { it.isFinite() && it >= 0.0 },
            provider = provider.take(40),
            model = model.take(80),
            detail = SensitiveDataRedactor.redact(detail).take(160)
        )
        val snapshot: List<AppMetricSample>
        val fileTarget: File?
        synchronized(lock) {
            inMemory.add(sample)
            while (inMemory.size > MAX_SAMPLES) {
                inMemory.removeAt(0)
            }
            _samples.value = inMemory.toList().reversed()
            snapshot = inMemory.toList()
            fileTarget = logFile
        }
        if (fileTarget != null) {
            pendingPersistJob = ioScope.launch {
                try {
                    val content = snapshot.joinToString("\n") { toJsonLine(it) }
                    fileTarget.writeText(content, Charsets.UTF_8)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    runCatching { Log.w(TAG, "Falha ao gravar métricas locais", t) }
                }
            }
        }
    }

    fun summarySnapshot(): MetricsSummarySnapshot {
        val list = _samples.value
        if (list.isEmpty()) return MetricsSummarySnapshot()
        val llm = list.filter { it.category == MetricCategory.LLM_CLOUD || it.category == MetricCategory.LLM_NATIVE }
        val avgLat = if (llm.isNotEmpty()) llm.map { it.durationMs }.average().toLong() else 0L
        val maxLat = llm.maxOfOrNull { it.durationMs } ?: 0L
        val ttfts = llm.mapNotNull { it.ttftMs }
        val avgTtft = if (ttfts.isNotEmpty()) ttfts.average().toLong() else 0L
        val lastTps = llm.firstOrNull { it.tokensPerSec != null }?.tokensPerSec
        val okCount = list.count { it.success }
        val successPct = ((okCount * 100.0) / list.size).toInt().coerceIn(0, 100)
        return MetricsSummarySnapshot(
            totalSamples = list.size,
            llmSamples = llm.size,
            avgLlmLatencyMs = avgLat,
            maxLlmLatencyMs = maxLat,
            avgTtftMs = avgTtft,
            lastTokensPerSec = lastTps,
            successRatePercent = successPct
        )
    }

    fun buildMetricsReportSection(maxItems: Int = 25): String {
        val list = _samples.value
        val summary = summarySnapshot()
        return buildString {
            appendLine()
            appendLine("=== MÉTRICAS DE DESEMPENHO (TELEMETRIA LOCAL) ===")
            appendLine("Total de amostras: ${summary.totalSamples} | Taxa de sucesso: ${summary.successRatePercent}%")
            appendLine(
                "LLM (${summary.llmSamples} turnos): Latência média=${summary.avgLlmLatencyMs}ms | " +
                    "Máx=${summary.maxLlmLatencyMs}ms | TTFT médio=${summary.avgTtftMs}ms" +
                    (summary.lastTokensPerSec?.let { " | Último tok/s=${String.format(Locale.US, "%.1f", it)}" } ?: "")
            )
            if (list.isEmpty()) {
                appendLine("(Nenhuma métrica registrada ainda.)")
            } else {
                list.take(maxItems).forEachIndexed { idx, s ->
                    val status = if (s.success) "OK" else "FAIL"
                    val ttftPart = s.ttftMs?.let { " ttft=${it}ms" } ?: ""
                    val tpsPart = s.tokensPerSec?.let { " ${String.format(Locale.US, "%.1f", it)} tok/s" } ?: ""
                    val modelPart = listOf(s.provider, s.model).filter { it.isNotBlank() }.joinToString("/")
                    val detailPart = if (s.detail.isNotBlank()) " [${s.detail}]" else ""
                    appendLine(
                        "#M${idx + 1} [${s.timestampIso}] ${s.category.name} ${s.operation} " +
                            "$status ${s.durationMs}ms$ttftPart$tpsPart" +
                            (if (modelPart.isNotBlank()) " ($modelPart)" else "") +
                            detailPart
                    )
                }
            }
        }
    }

    fun clearAll() {
        val fileTarget: File?
        synchronized(lock) {
            inMemory.clear()
            _samples.value = emptyList()
            fileTarget = logFile
        }
        pendingPersistJob = ioScope.launch {
            try {
                fileTarget?.delete()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                runCatching { Log.w(TAG, "Falha ao limpar arquivo de métricas", t) }
            }
        }
    }

    internal suspend fun awaitPendingWritesForTest() {
        pendingPersistJob?.join()
    }

    private fun toJsonLine(s: AppMetricSample): String = JSONObject().apply {
        put("ts", s.timestampIso)
        put("cat", s.category.name)
        put("op", s.operation)
        put("dur", s.durationMs)
        put("ok", s.success)
        if (s.ttftMs != null) put("ttft", s.ttftMs)
        if (s.tokensPerSec != null) put("tps", s.tokensPerSec)
        put("prov", s.provider)
        put("mod", s.model)
        put("det", s.detail)
    }.toString()

    private fun fromJsonLine(line: String): AppMetricSample? = runCatching {
        if (line.isBlank()) return null
        val obj = JSONObject(line)
        val cat = runCatching { MetricCategory.valueOf(obj.optString("cat")) }
            .getOrDefault(MetricCategory.SYSTEM)
        AppMetricSample(
            timestampIso = obj.optString("ts"),
            category = cat,
            operation = obj.optString("op"),
            durationMs = obj.optLong("dur", 0L),
            success = obj.optBoolean("ok", true),
            ttftMs = if (obj.has("ttft")) obj.optLong("ttft") else null,
            tokensPerSec = if (obj.has("tps")) obj.optDouble("tps") else null,
            provider = obj.optString("prov"),
            model = obj.optString("mod"),
            detail = obj.optString("det")
        )
    }.getOrNull()
}
