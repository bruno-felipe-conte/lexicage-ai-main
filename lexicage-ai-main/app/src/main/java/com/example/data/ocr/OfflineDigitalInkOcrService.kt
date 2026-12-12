package com.example.data.ocr

import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Immutable
enum class OfflineOcrModelState {
    Unknown,
    NotDownloaded,
    Downloading,
    Ready,
    Error
}

@Immutable
data class InkStrokeData(
    val xs: List<Float>,
    val ys: List<Float>,
    val timestamps: List<Long>
)

/**
 * Slot aberto de reconhecimento manuscrito offline (E24 / RF-53, RF-54).
 * Permite substituir ou mockar o motor local sem acoplar UI ou ViewModel ao ML Kit.
 */
interface OfflineHandwritingRecognizer {
    suspend fun isModelDownloaded(languageCode: String): Boolean
    suspend fun downloadModel(languageCode: String): Result<Unit>
    suspend fun recognize(strokes: List<InkStrokeData>, languageCode: String): Result<String>
}

/**
 * Mapeamento determinístico dos idiomas suportados em [LanguageCatalog]
 * e resolução dinâmica via BCP-47 para tags aceitas por `DigitalInkRecognitionModelIdentifier.fromLanguageTag`.
 */
object DigitalInkLanguageMapper {
    private val VALID_BCP47_REGEX = Regex("^[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})*$")

    fun toDigitalInkTag(languageCode: String?): String {
        val raw = languageCode?.trim().orEmpty()
        if (raw.isBlank()) return ""
        LanguageCatalog.ocrTagOrNull(raw)?.takeIf { it.isNotBlank() }?.let { return it }
        val normalizedBcp47 = raw.replace('_', '-')
        if (VALID_BCP47_REGEX.matches(normalizedBcp47)) {
            return normalizedBcp47
        }
        return ""
    }

    fun supportedIsoCodes(): Set<String> = LanguageCatalog.supportedOcrIsoCodes()
}

/**
 * Implementação on-device usando Google ML Kit Digital Ink Recognition (`19.0.0`).
 * Opera 100% offline após o download sob demanda do modelo de idioma (~20 MB).
 */
class MlKitDigitalInkRecognizer : OfflineHandwritingRecognizer {

    private fun resolveModel(languageCode: String): Result<DigitalInkRecognitionModel> = runCatching {
        val tag = DigitalInkLanguageMapper.toDigitalInkTag(languageCode)
        if (tag.isBlank()) {
            throw IllegalStateException("Escolha o idioma de estudo nos Ajustes antes de usar o OCR manuscrito.")
        }
        val identifier = DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag)
            ?: throw IllegalStateException("Modelo Digital Ink não suportado para o idioma '$tag'.")
        DigitalInkRecognitionModel.builder(identifier).build()
    }

    override suspend fun isModelDownloaded(languageCode: String): Boolean {
        val model = resolveModel(languageCode).getOrNull() ?: return false
        return runCatching {
            RemoteModelManager.getInstance().isModelDownloaded(model).awaitTask()
        }.getOrDefault(false)
    }

    override suspend fun downloadModel(languageCode: String): Result<Unit> =
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.OCR_WRITING,
            code = "ERR-OCR-MODEL-DOWNLOAD",
            operation = "MlKitDigitalInkRecognizer.downloadModel($languageCode)",
            userMessage = "Falha ao baixar o modelo de reconhecimento manuscrito offline ($languageCode).",
            metadata = mapOf("languageCode" to languageCode)
        ) {
            val model = resolveModel(languageCode).getOrThrow()
            val conditions = DownloadConditions.Builder().build()
            RemoteModelManager.getInstance().download(model, conditions).awaitTask()
        }

    override suspend fun recognize(
        strokes: List<InkStrokeData>,
        languageCode: String
    ): Result<String> = AppErrorReporter.runCatchingReported(
        domain = ErrorDomain.OCR_WRITING,
        code = "ERR-OCR-RECOGNIZE",
        operation = "MlKitDigitalInkRecognizer.recognize($languageCode)",
        userMessage = "Falha no reconhecimento manuscrito offline ($languageCode).",
        metadata = mapOf("languageCode" to languageCode, "strokes" to strokes.size.toString())
    ) {
        val validStrokes = strokes.filter { it.xs.isNotEmpty() && it.xs.size == it.ys.size }
        if (validStrokes.isEmpty()) {
            throw IllegalArgumentException("Nenhum traço manuscrito disponível para reconhecimento offline.")
        }
        val model = resolveModel(languageCode).getOrThrow()
        val downloaded = RemoteModelManager.getInstance().isModelDownloaded(model).awaitTask()
        if (!downloaded) {
            throw IllegalStateException(
                "Modelo de escrita offline (${DigitalInkLanguageMapper.toDigitalInkTag(languageCode)}) ainda não foi baixado."
            )
        }

        val ink = buildMlKitInk(validStrokes)
        val recognizer = DigitalInkRecognition.getClient(
            DigitalInkRecognizerOptions.builder(model).build()
        )
        try {
            val result = recognizer.recognize(ink).awaitTask()
            val topText = result.candidates.firstOrNull()?.text?.trim().orEmpty()
            if (topText.isBlank()) {
                throw IllegalStateException("Não foi possível reconhecer texto manuscrito nos traços desenhados.")
            }
            topText
        } finally {
            runCatching { recognizer.close() }
        }
    }

    companion object {
        private const val SYNTHETIC_STEP_MS = 16L

        internal fun buildMlKitInk(strokes: List<InkStrokeData>): Ink {
            val inkBuilder = Ink.builder()
            var syntheticClock = 1_000L
            for (stroke in strokes) {
                if (stroke.xs.isEmpty() || stroke.xs.size != stroke.ys.size) continue
                val strokeBuilder = Ink.Stroke.builder()
                val hasValidTimestamps = stroke.timestamps.size == stroke.xs.size
                var lastTs = -1L
                for (i in stroke.xs.indices) {
                    val rawTs = if (hasValidTimestamps) stroke.timestamps[i] else {
                        syntheticClock += SYNTHETIC_STEP_MS
                        syntheticClock
                    }
                    val monotonicTs = if (lastTs >= 0L && rawTs < lastTs) lastTs + 1L else rawTs
                    lastTs = monotonicTs
                    strokeBuilder.addPoint(Ink.Point.create(stroke.xs[i], stroke.ys[i], monotonicTs))
                }
                syntheticClock = maxOf(syntheticClock, lastTs + 120L)
                inkBuilder.addStroke(strokeBuilder.build())
            }
            return inkBuilder.build()
        }

        private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
            addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            addOnFailureListener { exc ->
                if (cont.isActive) cont.resumeWithException(exc)
            }
            addOnCanceledListener {
                if (cont.isActive) cont.cancel()
            }
        }
    }
}
