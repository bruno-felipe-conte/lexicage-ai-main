package com.example.flashcards

import com.example.model.FSRSCard
import com.example.model.FSRSRating
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * FSRS-4.5 – Free Spaced Repetition Scheduler (referência oficial open-spaced-repetition).
 * Implementa:
 * 1. Multiplicação correta de estabilidade pós-acerto: S' = S * (1 + growth).
 * 2. Fórmula oficial de estabilidade pós-lapso: nextForgetStability(d, s, r).
 * 3. Inicialização de card novo (reps == 0) verificada ANTES de r == 1.
 * 4. Precisão total Double sem arredondamento prematuro ao persistir.
 * 5. Agendamento de dueAt para o início do dia local (04:00 local) quando interval >= 1 dia,
 *    e now + 10 min para lapso imediato (AGAIN).
 * 6. Escala unificada de retenção 0..3 derivada de reps e stability.
 */
object FSRS {
    // Pesos padrão oficiais do FSRS-4.5 (open-spaced-repetition)
    private val w = doubleArrayOf(
        0.4872, 1.4003, 3.7145, 13.8206, 5.1618,
        1.2298, 0.8975, 0.0310, 1.6474, 0.1367,
        1.0461, 2.1072, 0.0793, 0.3246, 1.5870,
        0.2272, 2.8755
    )

    const val DECAY = -0.5
    const val FACTOR = 19.0 / 81.0
    const val TARGET_R = 0.9

    const val MIN_DIFFICULTY = 1.0
    const val MAX_DIFFICULTY = 10.0
    const val DEFAULT_DIFFICULTY = 5.0
    const val MIN_STABILITY = 0.1
    const val MAX_STABILITY = 36500.0
    const val DEFAULT_STABILITY = 2.0
    const val MIN_INTERVAL = 1
    const val MAX_INTERVAL = 36500
    const val LAPSE_RETRY_DELAY_MS = 10L * 60_000L // +10 min para revisão esquecida

    /** Inicializa a estabilidade a partir da primeira avaliação (rating 1-4). */
    fun initStability(rating: Int): Double {
        val r = rating.coerceIn(1, 4)
        val s = w[r - 1]
        return s.takeIf { it.isFinite() && it > 0 }?.coerceIn(MIN_STABILITY, MAX_STABILITY) ?: MIN_STABILITY
    }

    /** Inicializa a dificuldade a partir da primeira avaliação (rating 1-4). */
    fun initDifficulty(rating: Int): Double {
        val r = rating.coerceIn(1, 4)
        val d = w[4] - exp(w[5] * (r - 1)) + 1.0
        return d.takeIf { it.isFinite() }?.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY) ?: DEFAULT_DIFFICULTY
    }

    /** Calcula a próxima dificuldade após uma revisão com mean reversion. */
    fun nextDifficulty(difficulty: Double, rating: Int): Double {
        val safeD = difficulty.takeIf { it.isFinite() }?.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY) ?: DEFAULT_DIFFICULTY
        val r = rating.coerceIn(1, 4)
        val d0easy = initDifficulty(4)
        val delta = -w[6] * (r - 3)
        val raw = safeD + delta
        val next = w[7] * d0easy + (1.0 - w[7]) * raw
        return next.takeIf { it.isFinite() }?.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY) ?: DEFAULT_DIFFICULTY
    }

    /**
     * Calcula a estabilidade após uma lembrança bem-sucedida (rating 2-4).
     * Fórmula oficial FSRS-4.5: S' = S * (1 + exp(w8) * (11 - D) * S^(-w9) * (exp(w10*(1-R)) - 1) * hardPenalty * easyBonus)
     */
    fun nextRecallStability(difficulty: Double, stability: Double, retrievability: Double, rating: Int): Double {
        val r = rating.coerceIn(1, 4)
        if (!stability.isFinite() || stability <= 0) return initStability(r)
        val safeD = difficulty.takeIf { it.isFinite() }?.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY) ?: DEFAULT_DIFFICULTY
        val safeS = stability.coerceIn(MIN_STABILITY, MAX_STABILITY)
        val safeR = retrievability.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 1.0
        val hardPenalty = if (r == 2) w[15] else 1.0
        val easyBonus = if (r == 4) w[16] else 1.0
        val growth = exp(w[8]) *
            (11.0 - safeD) *
            safeS.pow(-w[9]) *
            (exp(w[10] * (1.0 - safeR)) - 1.0) *
            hardPenalty *
            easyBonus
        return (safeS * (1.0 + growth)).coerceIn(MIN_STABILITY, MAX_STABILITY)
    }

    /**
     * Calcula a estabilidade após um lapso / esquecimento (rating == 1 / AGAIN).
     * Fórmula oficial FSRS-4.5: S'_f = min(w11 * D^(-w12) * ((S + 1)^w13 - 1) * exp(w14 * (1 - R)), S)
     */
    fun nextForgetStability(difficulty: Double, stability: Double, retrievability: Double): Double {
        if (!stability.isFinite() || stability <= 0) return initStability(1)
        val safeD = difficulty.takeIf { it.isFinite() }?.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY) ?: DEFAULT_DIFFICULTY
        val safeS = stability.coerceIn(MIN_STABILITY, MAX_STABILITY)
        val safeR = retrievability.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 1.0
        val forgotten = w[11] *
            safeD.pow(-w[12]) *
            ((safeS + 1.0).pow(w[13]) - 1.0) *
            exp(w[14] * (1.0 - safeR))
        return min(forgotten, safeS).coerceIn(MIN_STABILITY, MAX_STABILITY)
    }

    /** Calcula o intervalo (dias) até a próxima revisão baseado na estabilidade e retenção desejada. */
    fun nextInterval(stability: Double, desiredRetention: Double = TARGET_R): Int {
        if (!stability.isFinite() || stability <= 0) return MIN_INTERVAL
        val safeS = stability.coerceIn(MIN_STABILITY, MAX_STABILITY)
        val safeR = desiredRetention.takeIf { it.isFinite() }?.coerceIn(0.85, 0.95) ?: TARGET_R
        val t = safeS * (safeR.pow(1.0 / DECAY) - 1.0) / FACTOR
        return t.takeIf { it.isFinite() }
            ?.roundToInt()
            ?.coerceIn(MIN_INTERVAL, MAX_INTERVAL) ?: MIN_INTERVAL
    }

    /** Calcula a retrievability após t dias desde a última revisão. */
    fun retrievability(t: Double, stability: Double): Double {
        if (!stability.isFinite() || stability <= 0 || !t.isFinite() || t < 0) return 1.0
        val r = (1.0 + FACTOR * t / stability).pow(DECAY)
        return r.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 1.0
    }

    /**
     * Deriva o retentionState canônico na escala única 0..3 a partir de reps e stability:
     * - 0 (NEW / Nova): reps <= 0
     * - 1 (LEARNING / Em Revisão): reps > 0 && stability < 3.0 dias
     * - 2 (CONSOLIDATED / Consolidada): reps > 0 && stability in 3.0..20.999 dias
     * - 3 (MASTERED / Dominada): reps > 0 && stability >= 21.0 dias
     */
    fun deriveRetentionState(reps: Int, stability: Double): Int = when {
        reps <= 0 -> 0
        stability < 3.0 -> 1
        stability < 21.0 -> 2
        else -> 3
    }

    /**
     * Agenda dueAt alinhado ao início do dia de estudo local (04:00 da manhã no fuso local, estilo Anki)
     * para intervalos >= 1 dia, ou now + 10 minutos quando o usuário esqueceu (rating == AGAIN).
     */
    fun computeNextDueAt(
        now: Long,
        intervalDays: Int,
        isLapse: Boolean,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        if (isLapse || intervalDays <= 0) {
            return now + LAPSE_RETRY_DELAY_MS
        }
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, intervalDays)
            set(Calendar.HOUR_OF_DAY, 4)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis.coerceAtLeast(now + 3_600_000L)
    }

    /**
     * Aplica o algoritmo de revisão FSRS-4.5 completo em um FSRSCard,
     * preservando precisão Double sem arredondamento prematuro.
     */
    fun review(
        card: FSRSCard,
        rating: FSRSRating,
        now: Long = System.currentTimeMillis(),
        desiredRetention: Double = TARGET_R
    ): FSRSCard {
        val r = rating.value.coerceIn(1, 4)
        val elapsedDays = if (card.lastReview > 0L) {
            ((now - card.lastReview) / 86_400_000.0).coerceAtLeast(0.0)
        } else {
            0.0
        }
        val currentRetrievability = if (card.reps == 0) 1.0 else retrievability(elapsedDays, card.stability)
        val newDiff = if (card.reps == 0) initDifficulty(r) else nextDifficulty(card.difficulty, r)
        val newStab = when {
            card.reps == 0 -> initStability(r)
            r == 1 -> nextForgetStability(card.difficulty, card.stability, currentRetrievability)
            else -> nextRecallStability(card.difficulty, card.stability, currentRetrievability, r)
        }
        val isLapse = r == 1
        val intervalDays = if (isLapse) 0 else nextInterval(newStab, desiredRetention)
        val nextReviewTime = computeNextDueAt(now = now, intervalDays = intervalDays, isLapse = isLapse)
        val newReps = card.reps + 1
        val newLapses = if (isLapse) card.lapses + 1 else card.lapses

        return card.copy(
            difficulty = newDiff,
            stability = newStab,
            retrievability = retrievability(0.0, newStab),
            reps = newReps,
            lapses = newLapses,
            lastReview = now,
            nextReview = nextReviewTime
        )
    }

    /**
     * Calcula os rótulos de intervalo previstos para todos os 4 botões SRS
     * sem mutar o cartão ou persistir estado no banco (Parte B / B1 + Parte C / C7).
     */
    fun previewIntervals(
        card: FSRSCard,
        now: Long = System.currentTimeMillis(),
        desiredRetention: Double = TARGET_R
    ): Map<FSRSRating, String> {
        return FSRSRating.entries.associateWith { rating ->
            if (rating == FSRSRating.AGAIN) {
                "+10m"
            } else {
                val simulated = review(
                    card = card,
                    rating = rating,
                    now = now,
                    desiredRetention = desiredRetention
                )
                val days = nextInterval(simulated.stability, desiredRetention)
                "+${days}d"
            }
        }
    }
}
