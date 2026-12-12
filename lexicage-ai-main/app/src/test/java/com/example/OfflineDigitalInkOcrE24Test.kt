package com.example

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.language.LanguagePresetRegistry
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.ocr.DigitalInkLanguageMapper
import com.example.data.ocr.InkStrokeData
import com.example.data.ocr.MlKitDigitalInkRecognizer
import com.example.data.ocr.OfflineHandwritingRecognizer
import com.example.data.ocr.OfflineOcrModelState
import com.example.model.ThemeConfig
import com.example.ui.screens.CanvasStroke
import com.example.ui.screens.DrawingCanvas
import com.example.ui.screens.WritingLabViewModel
import com.example.ui.theme.MyApplicationTheme
import com.google.mlkit.vision.digitalink.recognition.Ink
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Testes da Etapa 24 (E24 — RF-53, RF-54, RNF-22, RNF-24):
 * - Mapeamento determinístico dos 7 idiomas de LanguagePreset para Digital Ink.
 * - Conversão de CanvasStroke -> Ink com timestamps monotônicos.
 * - Execução 100% offline no modo NATIVE via OfflineHandwritingRecognizer.
 * - Estados do botão OCR e download sob demanda no DrawingCanvas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineDigitalInkOcrE24Test {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeOfflineRecognizer(
        var downloaded: Boolean = false,
        var failDownload: Boolean = false,
        var recognizedOutput: String = "Bonjour tout le monde"
    ) : OfflineHandwritingRecognizer {
        var lastLanguageRequested: String? = null
        var recognizeCalls = 0
        var downloadCalls = 0

        override suspend fun isModelDownloaded(languageCode: String): Boolean {
            lastLanguageRequested = languageCode
            return downloaded
        }

        override suspend fun downloadModel(languageCode: String): Result<Unit> {
            downloadCalls++
            lastLanguageRequested = languageCode
            return if (failDownload) {
                Result.failure(IllegalStateException("Sem internet para baixar modelo"))
            } else {
                downloaded = true
                Result.success(Unit)
            }
        }

        override suspend fun recognize(strokes: List<InkStrokeData>, languageCode: String): Result<String> {
            recognizeCalls++
            lastLanguageRequested = languageCode
            if (!downloaded) {
                return Result.failure(IllegalStateException("Modelo não baixado"))
            }
            if (strokes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Sem traços"))
            }
            return Result.success(recognizedOutput)
        }
    }

    @Test
    fun languageMapper_mapsAllElevenPresetsToValidDigitalInkTags() {
        val allPresets = LanguagePresetRegistry.allPresets
        assertEquals(11, allPresets.size)
        allPresets.forEach { preset ->
            val tag = DigitalInkLanguageMapper.toDigitalInkTag(preset.isoCode)
            assertTrue("Tag vazia para ${preset.isoCode}", tag.isNotBlank())
            assertTrue("ISO ${preset.isoCode} não está no mapa", preset.isoCode in DigitalInkLanguageMapper.supportedIsoCodes())
        }
        assertEquals("pt-BR", DigitalInkLanguageMapper.toDigitalInkTag("pt"))
        assertEquals("en-US", DigitalInkLanguageMapper.toDigitalInkTag("en"))
        assertEquals("ja", DigitalInkLanguageMapper.toDigitalInkTag("ja"))
        assertEquals("ru", DigitalInkLanguageMapper.toDigitalInkTag("ru"))
        assertEquals("zh-Hani-CN", DigitalInkLanguageMapper.toDigitalInkTag("zh"))
        assertEquals("no", DigitalInkLanguageMapper.toDigitalInkTag("nb"))
        assertEquals("no", DigitalInkLanguageMapper.toDigitalInkTag("no"))
        assertEquals("th", DigitalInkLanguageMapper.toDigitalInkTag("th"))
    }

    @Test
    fun buildMlKitInk_preservesAndNormalizesMonotonicTimestamps() {
        val stroke = CanvasStroke(
            points = listOf(Offset(10f, 20f), Offset(30f, 40f), Offset(50f, 60f)),
            strokeWidth = 6f,
            isEraser = false,
            timestamps = listOf(100L, 90L, 120L) // timestamp fora de ordem deve ser normalizado
        )
        val ink = MlKitDigitalInkRecognizer.buildMlKitInk(listOf(stroke.toInkStrokeData()))
        assertEquals(1, ink.strokes.size)
        val firstStroke = ink.strokes.first() as Ink.Stroke
        val pts = firstStroke.points
        assertEquals(3, pts.size)
        assertTrue(pts[1].timestamp!! > pts[0].timestamp!!)
        assertTrue(pts[2].timestamp!! >= pts[1].timestamp!!)
    }

    @Test
    fun writingLabViewModel_runs100PercentOfflineOcrInNativeMode() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = WritingLabViewModel(app)
        try {
            val fake = FakeOfflineRecognizer(downloaded = false, recognizedOutput = "Hola mundo")
            vm.offlineRecognizer = fake

            // 1. Estado inicial não baixado
            assertEquals(OfflineOcrModelState.NotDownloaded, vm.refreshOfflineOcrModelStateDirect("es"))

            // 2. Download sob demanda
            val dl = vm.downloadOfflineOcrModelDirect("es")
            assertTrue(dl.isSuccess)
            assertEquals(OfflineOcrModelState.Ready, vm.offlineOcrModelState.value)

            // 3. Adiciona traço e executa OCR em modo estritamente offline (NATIVE sem cloud fallback)
            vm.updateDraftText("")
            vm.addStroke(
                CanvasStroke(
                    points = listOf(Offset(12f, 12f), Offset(48f, 48f)),
                    strokeWidth = 8f,
                    timestamps = listOf(1000L, 1020L)
                )
            )
            val nativeConfig = LLMConfig(provider = LLMProvider.NATIVE, allowCloudFallbackInNative = false)
            val ocrRes = vm.runHandwritingOcrDirect(
                base64Image = "",
                config = nativeConfig,
                targetLanguageCode = "es"
            )
            assertTrue(ocrRes.isSuccess)
            assertEquals("Hola mundo", ocrRes.getOrNull())
            assertEquals("es-ES", fake.lastLanguageRequested)
            assertEquals(1, fake.recognizeCalls)
            assertTrue(vm.draftText.value.contains("Hola mundo"))
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun drawingCanvas_enablesOcrOfflineWhenModelReadyAndShowsDownloadButtonWhenMissing() {
        var downloadClicked = false
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                DrawingCanvas(
                    strokes = listOf(CanvasStroke(listOf(Offset(5f, 5f), Offset(25f, 25f)), 6f)),
                    onAddStroke = {},
                    onUndo = {},
                    onRedo = {},
                    onClear = {},
                    canUndo = true,
                    canRedo = false,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onExportAndPerformOcr = {},
                    isPerformingOcr = false,
                    isOcrOfflineBlocked = true,
                    offlineOcrModelState = OfflineOcrModelState.NotDownloaded,
                    onDownloadOfflineOcrModel = { downloadClicked = true }
                )
            }
        }

        // Sem modelo baixado: OCR bloqueado e botão de download sob demanda visível
        composeRule.onNodeWithTag("button_convert_ocr").assertIsNotEnabled()
        composeRule.onNodeWithTag("button_download_offline_ocr_model").assertIsDisplayed().performClick()
        assertTrue(downloadClicked)
    }

    @Test
    fun drawingCanvas_enablesOcrOfflineButtonWhenDigitalInkModelIsReady() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                DrawingCanvas(
                    strokes = listOf(CanvasStroke(listOf(Offset(5f, 5f), Offset(25f, 25f)), 6f)),
                    onAddStroke = {},
                    onUndo = {},
                    onRedo = {},
                    onClear = {},
                    canUndo = true,
                    canRedo = false,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onExportAndPerformOcr = {},
                    isPerformingOcr = false,
                    isOcrOfflineBlocked = true,
                    offlineOcrModelState = OfflineOcrModelState.Ready
                )
            }
        }

        composeRule.onNodeWithTag("button_convert_ocr").assertIsEnabled()
    }
}
