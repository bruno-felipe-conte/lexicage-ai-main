package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.core.study.DailyReviewReminderWorker
import com.example.data.StudyRhythmRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Testes da Etapa 18 (ADR 0017 / Onda UX-3):
 * - Ritmo semanal não-punitivo (faltar um dia não zera os demais dias da semana).
 * - Persistência de meta diária (3/5/10) e lembrete opt-in (desligado por padrão).
 * - DailyStudyReminderWorker encerra com sucesso sem incomodar quando desligado ou já estudou hoje.
 */
@RunWith(RobolectricTestRunner::class)
class StudyRhythmAndReminderE18Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lexicage_study_rhythm_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `ritmo semanal conta dias com folga sem zerar quando ha dia vazio`() {
        val repo = StudyRhythmRepository(context)
        repo.recordStudyActivity("2026-11-18")
        repo.recordStudyActivity("2026-11-20") // dia 19 vazio — não zera!
        repo.recordStudyActivity("2026-11-23")
        repo.refresh("2026-11-23")

        val snap = repo.snapshot.value
        assertEquals(3, snap.daysStudiedLast7)
        assertTrue(snap.studiedToday)
        assertFalse("Lembrete deve iniciar desligado por padrão", snap.reminderEnabled)
        assertEquals(7, snap.last7DaysActive.size)
        assertTrue(snap.last7DaysActive.last())
    }

    @Test
    fun `persiste meta diaria flexivel e preferencia de lembrete opt-in`() {
        val repo = StudyRhythmRepository(context)
        repo.setDailyWordGoal(10)
        repo.setWeeklyGoalDays(5)
        repo.setReminderEnabled(true, hour = 19)

        val reloaded = StudyRhythmRepository(context).snapshot.value
        assertEquals(10, reloaded.dailyWordGoal)
        assertEquals(5, reloaded.weeklyGoalDays)
        assertTrue(reloaded.reminderEnabled)
        assertEquals(19, reloaded.reminderHour)
    }

    @Test
    fun `DailyReviewReminderWorker conclui silenciosamente quando desligado ou ja estudou hoje`() = runBlocking {
        val workerDisabled = TestListenableWorkerBuilder<DailyReviewReminderWorker>(context).build()
        assertTrue(workerDisabled.doWork() is ListenableWorker.Result.Success)

        val repo = StudyRhythmRepository(context)
        repo.setReminderEnabled(true)
        repo.recordStudyActivity() // já estudou hoje

        val workerAlreadyStudied = TestListenableWorkerBuilder<DailyReviewReminderWorker>(context).build()
        assertTrue(workerAlreadyStudied.doWork() is ListenableWorker.Result.Success)
    }
}
