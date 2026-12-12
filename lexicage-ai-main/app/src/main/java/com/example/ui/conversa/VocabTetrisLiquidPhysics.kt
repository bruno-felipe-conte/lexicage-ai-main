package com.example.ui.conversa

import android.view.Surface
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.example.data.tetris.VocabTetrisEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Estado físico instantâneo do líquido dentro das peças do Vocab Tetris (E66 / RF-226).
 * Valores em coordenadas de tela (X crescente para a direita, Y crescente para baixo).
 */
@Immutable
data class GravityLiquidState(
    val downX: Float = 0f,
    val downY: Float = 1f,
    val sloshAngleRad: Float = 0f,
    val waveAmplitudeFraction: Float = 0f,
    val wavePhaseRad: Float = 0f
) {
    /**
     * Vetor unitário efetivo da "gravidade aparente" do líquido combinando a gravidade real
     * na tela com o ângulo momentâneo de balanço (*slosh*).
     */
    fun effectiveGravityUnitVector(): Pair<Float, Float> {
        val norm = hypot(downX, downY)
        val ux = if (norm > 1e-4f) downX / norm else 0f
        val uy = if (norm > 1e-4f) downY / norm else 1f
        if (abs(sloshAngleRad) < 1e-5f) return ux to uy
        val c = cos(sloshAngleRad)
        val s = sin(sloshAngleRad)
        val rx = ux * c - uy * s
        val ry = ux * s + uy * c
        val rNorm = hypot(rx, ry)
        return if (rNorm > 1e-4f) (rx / rNorm) to (ry / rNorm) else (0f to 1f)
    }

    companion object {
        val STATIC_DOWN = GravityLiquidState()
    }
}

/**
 * Converte leituras dos sensores do Android (`TYPE_GRAVITY` ou `TYPE_ACCELEROMETER`, no sistema
 * natural do dispositivo onde repouso vertical tem `ay ≈ +9.81`) para o vetor normalizado "para baixo"
 * em coordenadas de tela, compensando a rotação atual do display.
 */
fun mapSensorGravityToScreenDown(
    ax: Float,
    ay: Float,
    displayRotation: Int,
    fallbackDownX: Float = 0f,
    fallbackDownY: Float = 1f,
    flatThreshold: Float = 1.2f
): Pair<Float, Float> {
    // Em Android, a leitura do acelerômetro/gravidade é a força normal (-g_real):
    // g_real no referencial natural do aparelho é (-ax, -ay).
    val (sx, sy) = when (displayRotation) {
        Surface.ROTATION_90 -> -ay to -ax
        Surface.ROTATION_180 -> ax to -ay
        Surface.ROTATION_270 -> ay to ax
        else -> -ax to ay // Surface.ROTATION_0
    }
    val mag = hypot(sx, sy)
    if (mag < flatThreshold || !mag.isFinite()) {
        val fMag = hypot(fallbackDownX, fallbackDownY)
        return if (fMag > 1e-4f && fMag.isFinite()) {
            (fallbackDownX / fMag) to (fallbackDownY / fMag)
        } else {
            0f to 1f
        }
    }
    return (sx / mag) to (sy / mag)
}

/**
 * Simulador leve de suavização + oscilação harmônica amortecida (*slosh*) para o líquido.
 * Suspende naturalmente em repouso (`isSettled() == true`) evitando trabalho contínuo de CPU.
 */
class LiquidSloshSimulator {
    private var smoothDownX: Float = 0f
    private var smoothDownY: Float = 1f
    private var sloshAngleRad: Float = 0f
    private var sloshAngularVel: Float = 0f
    private var waveAmplitudeFraction: Float = 0f
    private var wavePhaseRad: Float = 0f
    private var hasReceivedSample: Boolean = false

    fun currentState(reducedMotion: Boolean = false): GravityLiquidState {
        if (reducedMotion) return GravityLiquidState.STATIC_DOWN
        return GravityLiquidState(
            downX = smoothDownX,
            downY = smoothDownY,
            sloshAngleRad = sloshAngleRad,
            waveAmplitudeFraction = waveAmplitudeFraction,
            wavePhaseRad = wavePhaseRad
        )
    }

    fun isSettled(): Boolean =
        abs(sloshAngleRad) < 0.002f &&
            abs(sloshAngularVel) < 0.01f &&
            waveAmplitudeFraction < 0.002f

    fun reset(): GravityLiquidState {
        smoothDownX = 0f
        smoothDownY = 1f
        sloshAngleRad = 0f
        sloshAngularVel = 0f
        waveAmplitudeFraction = 0f
        wavePhaseRad = 0f
        hasReceivedSample = false
        return GravityLiquidState.STATIC_DOWN
    }

    fun onGravitySample(
        screenDownX: Float,
        screenDownY: Float,
        dtSeconds: Float,
        reducedMotion: Boolean
    ): GravityLiquidState {
        if (reducedMotion) return reset()
        val norm = hypot(screenDownX, screenDownY)
        if (norm < 1e-4f || !norm.isFinite()) return currentState(false)
        val targetX = screenDownX / norm
        val targetY = screenDownY / norm
        val safeDt = dtSeconds.coerceIn(0.001f, 0.05f)

        if (!hasReceivedSample) {
            smoothDownX = targetX
            smoothDownY = targetY
            hasReceivedSample = true
            return currentState(false)
        }

        val prevAngle = atan2(smoothDownY.toDouble(), smoothDownX.toDouble()).toFloat()
        val alpha = 1f - exp(-safeDt * 12f)
        val nx = smoothDownX + (targetX - smoothDownX) * alpha
        val ny = smoothDownY + (targetY - smoothDownY) * alpha
        val nMag = hypot(nx, ny)
        if (nMag > 1e-4f) {
            smoothDownX = nx / nMag
            smoothDownY = ny / nMag
        }
        val nextAngle = atan2(smoothDownY.toDouble(), smoothDownX.toDouble()).toFloat()
        val deltaAngle = normalizeSignedAngle(nextAngle - prevAngle)

        // Impulso contrário à rotação para dar sensação física de inércia líquida
        sloshAngularVel = (sloshAngularVel - deltaAngle * 14f).coerceIn(-4.5f, 4.5f)
        val impulseWave = (abs(deltaAngle) * 0.45f).coerceAtMost(0.08f)
        waveAmplitudeFraction = maxOf(waveAmplitudeFraction, impulseWave).coerceIn(0f, 0.08f)

        integrateOscillator(safeDt)
        return currentState(false)
    }

    fun stepDecay(dtSeconds: Float, reducedMotion: Boolean): GravityLiquidState {
        if (reducedMotion) return reset()
        val safeDt = dtSeconds.coerceIn(0.001f, 0.05f)
        integrateOscillator(safeDt)
        return currentState(false)
    }

    private fun integrateOscillator(dt: Float) {
        val stiffness = 36f
        val damping = 4.5f
        val accel = -stiffness * sloshAngleRad - damping * sloshAngularVel
        sloshAngularVel += accel * dt
        sloshAngleRad = (sloshAngleRad + sloshAngularVel * dt).coerceIn(-0.22f, 0.22f)

        wavePhaseRad = ((wavePhaseRad + dt * 9.5f) % (2f * PI.toFloat()))
        waveAmplitudeFraction *= exp(-dt * 3.8f)

        if (abs(sloshAngleRad) < 0.001f && abs(sloshAngularVel) < 0.005f) {
            sloshAngleRad = 0f
            sloshAngularVel = 0f
        }
        if (waveAmplitudeFraction < 0.001f) {
            waveAmplitudeFraction = 0f
        }
    }

    private fun normalizeSignedAngle(rad: Float): Float {
        var r = rad
        val twoPi = (2.0 * PI).toFloat()
        val pi = PI.toFloat()
        while (r > pi) r -= twoPi
        while (r < -pi) r += twoPi
        return r
    }
}

/**
 * Calcula a área do retângulo `[left, top, right, bottom]` que satisfaz `x * gx + y * gy >= threshold`
 * via recorte de Sutherland-Hodgman contra semiplano e fórmula de Shoelace.
 */
internal fun clipRectHalfPlaneArea(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    gx: Float,
    gy: Float,
    threshold: Float
): Float {
    if (right <= left || bottom <= top) return 0f
    var poly = listOf(
        Offset(left, top),
        Offset(right, top),
        Offset(right, bottom),
        Offset(left, bottom)
    )
    val out = ArrayList<Offset>(5)
    val count = poly.size
    for (i in 0 until count) {
        val curr = poly[i]
        val next = poly[(i + 1) % count]
        val dCurr = curr.x * gx + curr.y * gy - threshold
        val dNext = next.x * gx + next.y * gy - threshold
        val inCurr = dCurr >= 0f
        val inNext = dNext >= 0f
        when {
            inCurr && inNext -> out.add(next)
            inCurr && !inNext -> {
                val denom = dCurr - dNext
                if (abs(denom) > 1e-6f) {
                    val t = (dCurr / denom).coerceIn(0f, 1f)
                    out.add(Offset(curr.x + (next.x - curr.x) * t, curr.y + (next.y - curr.y) * t))
                }
            }
            !inCurr && inNext -> {
                val denom = dCurr - dNext
                if (abs(denom) > 1e-6f) {
                    val t = (dCurr / denom).coerceIn(0f, 1f)
                    out.add(Offset(curr.x + (next.x - curr.x) * t, curr.y + (next.y - curr.y) * t))
                }
                out.add(next)
            }
        }
    }
    if (out.size < 3) return 0f
    var sum = 0f
    val m = out.size
    for (i in 0 until m) {
        val a = out[i]
        val b = out[(i + 1) % m]
        sum += a.x * b.y - b.x * a.y
    }
    return abs(sum) * 0.5f
}

/**
 * Soma exatamente a área submersa de todas as células da peça sob o nível `x * gx + y * gy >= threshold`.
 */
internal fun computePieceSubmergedArea(
    piece: ContinuousTetrisPiece,
    cellWidthPx: Float,
    cellHeightPx: Float,
    gx: Float,
    gy: Float,
    threshold: Float
): Float {
    var total = 0f
    for ((r, c) in piece.cells) {
        total += clipRectHalfPlaneArea(
            left = c * cellWidthPx,
            top = r * cellHeightPx,
            right = (c + 1) * cellWidthPx,
            bottom = (r + 1) * cellHeightPx,
            gx = gx,
            gy = gy,
            threshold = threshold
        )
    }
    return total
}

/**
 * Encontra o nível `threshold` (por busca binária sobre a projeção das células) para que
 * a fração real de área preenchida da peça corresponda exatamente a [fillFraction] (`0f..1f`),
 * garantindo conservação de volume em qualquer ângulo ou formato assimétrico (`L`, `T`, `S`, `Z`).
 */
internal fun solveLiquidLevelThreshold(
    piece: ContinuousTetrisPiece,
    cellWidthPx: Float,
    cellHeightPx: Float,
    gx: Float,
    gy: Float,
    fillFraction: Float
): Float {
    val clamped = fillFraction.coerceIn(0f, 1f)
    if (piece.cells.isEmpty() || cellWidthPx <= 0f || cellHeightPx <= 0f) return 0f

    var minProj = Float.POSITIVE_INFINITY
    var maxProj = Float.NEGATIVE_INFINITY
    for ((r, c) in piece.cells) {
        val x0 = c * cellWidthPx
        val x1 = (c + 1) * cellWidthPx
        val y0 = r * cellHeightPx
        val y1 = (r + 1) * cellHeightPx
        val p00 = x0 * gx + y0 * gy
        val p10 = x1 * gx + y0 * gy
        val p11 = x1 * gx + y1 * gy
        val p01 = x0 * gx + y1 * gy
        minProj = minOf(minProj, p00, p10, p11, p01)
        maxProj = maxOf(maxProj, p00, p10, p11, p01)
    }
    if (clamped <= 0f) return maxProj + 1f
    if (clamped >= 1f) return minProj - 1f

    val totalArea = piece.cells.size * cellWidthPx * cellHeightPx
    val targetArea = totalArea * clamped
    var lo = minProj
    var hi = maxProj
    // Como a área submersa decresce monotonicamente conforme threshold cresce (x*g >= t):
    repeat(12) {
        val mid = (lo + hi) * 0.5f
        val area = computePieceSubmergedArea(piece, cellWidthPx, cellHeightPx, gx, gy, mid)
        if (area > targetArea) {
            lo = mid
        } else {
            hi = mid
        }
    }
    return (lo + hi) * 0.5f
}

internal data class LiquidRenderPaths(
    val fillPath: Path,
    val meniscusPath: Path
)

/**
 * Gera os `Path`s de preenchimento e da linha de superfície (*menisco*) alinhados ao vetor de gravidade,
 * prontos para serem desenhados dentro do `clipPath(piecePath)`.
 */
internal fun buildLiquidFillAndMeniscusPaths(
    piece: ContinuousTetrisPiece,
    cellWidthPx: Float,
    cellHeightPx: Float,
    liquidState: GravityLiquidState,
    fillFraction: Float
): LiquidRenderPaths {
    val fillPath = Path()
    val meniscusPath = Path()
    if (piece.cells.isEmpty() || cellWidthPx <= 0f || cellHeightPx <= 0f || fillFraction <= 0f) {
        return LiquidRenderPaths(fillPath, meniscusPath)
    }

    val (gx, gy) = liquidState.effectiveGravityUnitVector()
    val threshold = solveLiquidLevelThreshold(
        piece = piece,
        cellWidthPx = cellWidthPx,
        cellHeightPx = cellHeightPx,
        gx = gx,
        gy = gy,
        fillFraction = fillFraction
    )

    val minX = piece.minCol * cellWidthPx
    val maxX = (piece.maxCol + 1) * cellWidthPx
    val minY = piece.minRow * cellHeightPx
    val maxY = (piece.maxRow + 1) * cellHeightPx
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val diag = hypot(maxX - minX, maxY - minY).coerceAtLeast(maxOf(cellWidthPx, cellHeightPx))
    val halfSpan = diag + maxOf(cellWidthPx, cellHeightPx)
    val depth = diag * 2.2f

    // Âncora garantida sobre a linha x * gx + y * gy == threshold
    val centerDot = cx * gx + cy * gy
    val anchorX = cx + (threshold - centerDot) * gx
    val anchorY = cy + (threshold - centerDot) * gy

    // Vetor tangente paralelo à superfície do líquido
    val tx = -gy
    val ty = gx

    val ampFraction = liquidState.waveAmplitudeFraction.coerceIn(0f, 0.08f)
    val ampPx = if (ampFraction > 0.002f) diag * ampFraction else 0f
    val segments = if (ampPx > 0.25f) 10 else 1

    val surfacePts = ArrayList<Offset>(segments + 1)
    for (i in 0..segments) {
        val frac = i.toFloat() / segments.toFloat()
        val s = -halfSpan + (2f * halfSpan * frac)
        val wave = if (ampPx > 0.25f) {
            sin(frac * 2f * PI.toFloat() + liquidState.wavePhaseRad) * ampPx
        } else {
            0f
        }
        surfacePts.add(
            Offset(
                x = anchorX + tx * s + gx * wave,
                y = anchorY + ty * s + gy * wave
            )
        )
    }

    val first = surfacePts.first()
    val last = surfacePts.last()
    meniscusPath.moveTo(first.x, first.y)
    fillPath.moveTo(first.x, first.y)
    for (i in 1 until surfacePts.size) {
        val pt = surfacePts[i]
        meniscusPath.lineTo(pt.x, pt.y)
        fillPath.lineTo(pt.x, pt.y)
    }
    fillPath.lineTo(last.x + gx * depth, last.y + gy * depth)
    fillPath.lineTo(first.x + gx * depth, first.y + gy * depth)
    fillPath.close()

    return LiquidRenderPaths(fillPath = fillPath, meniscusPath = meniscusPath)
}

/**
 * Calcula a fração normalizada (`0f..1f`) do preenchimento visual a partir da força de uso `0..12`.
 */
internal fun liquidFillFractionForStrength(strength: Float, isMiniPreview: Boolean): Float {
    val minFill = if (isMiniPreview) 0.15f else 0.12f
    return strength.coerceIn(minFill, 0.94f)
}

internal fun liquidIsStudied(uses: Int): Boolean = uses >= VocabTetrisEngine.MAX_WORD_USES
