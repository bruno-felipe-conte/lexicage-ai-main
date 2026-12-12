package com.example

import androidx.compose.ui.geometry.Offset
import com.example.ui.screens.CanvasStroke
import com.example.ui.screens.WritingLabViewModel
import com.example.ui.screens.distancePointToSegment
import com.example.ui.screens.isPointNearStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DrawingCanvasEraserAndTouchTest {

    @Test
    fun testDistancePointToSegment_preciseCalculations() {
        // Ponto exatamente sobre o segmento (0,0) -> (100,0)
        val p1 = Offset(50f, 0f)
        val dist1 = distancePointToSegment(p1, Offset(0f, 0f), Offset(100f, 0f))
        assertEquals(0f, dist1, 0.001f)

        // Ponto ortogonal a 10px de distância do meio do segmento
        val p2 = Offset(50f, 10f)
        val dist2 = distancePointToSegment(p2, Offset(0f, 0f), Offset(100f, 0f))
        assertEquals(10f, dist2, 0.001f)

        // Ponto além da ponta final do segmento (120, 0)
        val p3 = Offset(120f, 0f)
        val dist3 = distancePointToSegment(p3, Offset(0f, 0f), Offset(100f, 0f))
        assertEquals(20f, dist3, 0.001f)
    }

    @Test
    fun testIsPointNearStroke_detectsIntersection() {
        val stroke = CanvasStroke(
            points = listOf(Offset(10f, 10f), Offset(50f, 50f), Offset(100f, 50f)),
            strokeWidth = 4f
        )

        // Ponto bem próximo do meio do segmento (30, 30)
        assertTrue(isPointNearStroke(Offset(31f, 29f), stroke, threshold = 10f))

        // Ponto distante (200, 200)
        assertFalse(isPointNearStroke(Offset(200f, 200f), stroke, threshold = 10f))
    }

    @Test
    fun testWritingLabViewModel_strokeEraserAndUndo() {
        val app = RuntimeEnvironment.getApplication()
        val viewModel = WritingLabViewModel(app)
        try {
            val stroke1 = CanvasStroke(points = listOf(Offset(10f, 10f), Offset(20f, 20f)), strokeWidth = 4f)
            val stroke2 = CanvasStroke(points = listOf(Offset(50f, 50f), Offset(60f, 60f)), strokeWidth = 4f)

            viewModel.clearCanvas()
            viewModel.addStroke(stroke1)
            viewModel.addStroke(stroke2)

            assertEquals(2, viewModel.canvasStrokes.value.size)

            // Apagar apenas o stroke1 via borracha inteligente (Stroke Eraser)
            viewModel.removeStroke(stroke1)

            // stroke2 deve permanecer intacto
            assertEquals(1, viewModel.canvasStrokes.value.size)
            assertEquals(stroke2, viewModel.canvasStrokes.value.first())

            // Ao dar Undo, o stroke1 apagado pela borracha deve ser restaurado!
            viewModel.undoStroke()
            assertEquals(0, viewModel.canvasStrokes.value.size)

            viewModel.redoStroke()
            assertEquals(1, viewModel.canvasStrokes.value.size)
        } finally {
            viewModel.clearForTest()
        }
    }

    @Test
    fun testWritingLabViewModel_stylusOnlyModeToggle() {
        val app = RuntimeEnvironment.getApplication()
        val viewModel = WritingLabViewModel(app)
        try {
            val initial = viewModel.isStylusOnlyMode.value
            viewModel.toggleStylusOnlyMode()
            assertEquals(!initial, viewModel.isStylusOnlyMode.value)

            viewModel.toggleStylusOnlyMode()
            assertEquals(initial, viewModel.isStylusOnlyMode.value)
        } finally {
            viewModel.clearForTest()
        }
    }

    @Test
    fun testWritingLabViewModel_dismissOcrNoticeAndClearAnalysis() {
        val app = RuntimeEnvironment.getApplication()
        val viewModel = WritingLabViewModel(app)
        try {
            // Limpeza de análise
            viewModel.clearAnalysis()
            assertEquals(null, viewModel.analysisResult.value)

            // Descarte do aviso de OCR
            viewModel.dismissOcrNotice()
            assertEquals(null, viewModel.ocrNotice.value)
            assertEquals(null, viewModel.ocrErrorNotice.value)
        } finally {
            viewModel.clearForTest()
        }
    }
}
