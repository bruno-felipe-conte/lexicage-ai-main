package com.example.core.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.Base64
import com.example.ui.screens.CanvasStroke
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * A8: Exportador offscreen de traços para OCR (Gemini Vision / ML Kit).
 * Mantém fundo branco puro (#FFFFFF) e tinta preta (#000000) independentes do tema visual da tela.
 */
object InkExport {
    fun exportStrokesHighResolutionBase64(strokes: List<CanvasStroke>, scale: Float = 1.5f): String {
        val activeStrokes = strokes.filter { !it.isEraser && it.points.isNotEmpty() }
        if (activeStrokes.isEmpty()) return ""

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        activeStrokes.forEach { stroke ->
            stroke.points.forEach { pt ->
                minX = min(minX, pt.x)
                minY = min(minY, pt.y)
                maxX = max(maxX, pt.x)
                maxY = max(maxY, pt.y)
            }
        }

        if (maxX <= minX) maxX = minX + 4f
        if (maxY <= minY) maxY = minY + 4f

        val padding = 20f
        val cropMinX = max(0f, minX - padding)
        val cropMinY = max(0f, minY - padding)
        val rawW = (maxX - minX) + padding * 2
        val rawH = (maxY - minY) + padding * 2

        val targetW = (rawW * scale).toInt().coerceIn(160, 2048)
        val targetH = (rawH * scale).toInt().coerceIn(160, 2048)

        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Exceção intencional para OCR: sempre preto sobre branco puro.
        canvas.drawColor(Color.WHITE)

        val strokePaint = Paint().apply {
            color = Color.BLACK
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val eraserPaint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        strokes.forEach { stroke ->
            val paint = if (stroke.isEraser) eraserPaint else strokePaint
            paint.strokeWidth = (stroke.strokeWidth * scale).coerceAtLeast(4f)

            if (stroke.points.size > 1) {
                val path = Path().apply {
                    val first = stroke.points.first()
                    moveTo((first.x - cropMinX) * scale, (first.y - cropMinY) * scale)
                    for (i in 1 until stroke.points.size) {
                        val p = stroke.points[i]
                        lineTo((p.x - cropMinX) * scale, (p.y - cropMinY) * scale)
                    }
                }
                canvas.drawPath(path, paint)
            } else if (stroke.points.isNotEmpty()) {
                val p = stroke.points.first()
                canvas.drawCircle(
                    (p.x - cropMinX) * scale,
                    (p.y - cropMinY) * scale,
                    paint.strokeWidth / 2,
                    paint
                )
            }
        }

        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }
}