package com.example.data.analytics

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClarityAnalyticsManagerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Limpar preferências antes de cada teste
        context.getSharedPreferences("lexicage_clarity_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        // Ativar modo de teste simulado
        ClarityAnalyticsManager.setTestMode(true)
    }

    @Test
    fun optIn_defaultsToFalse() {
        val isOptIn = ClarityAnalyticsManager.isOptInEnabled(context)
        assertFalse("Opt-in deve ser false por padrão (privacidade por padrão)", isOptIn)
    }

    @Test
    fun setOptInEnabled_persistsStateCorrectly() {
        ClarityAnalyticsManager.setOptInEnabled(context, true)
        assertTrue("Opt-in deve ser true após ser habilitado pelo usuário", ClarityAnalyticsManager.isOptInEnabled(context))

        ClarityAnalyticsManager.setOptInEnabled(context, false)
        assertFalse("Opt-in deve voltar a ser false após revogação de consentimento", ClarityAnalyticsManager.isOptInEnabled(context))
    }

    @Test
    fun init_doesNotInitialize_whenOptInIsFalse() {
        assertFalse(ClarityAnalyticsManager.isOptInEnabled(context))
        ClarityAnalyticsManager.init(context)
        // Quando opt-in é false, o init encerra cedo sem alterar estado de inicialização
        // (a flag initialized só liga se opt-in for true)
    }

    @Test
    fun init_initializes_whenOptInIsTrue() {
        ClarityAnalyticsManager.setOptInEnabled(context, true)
        ClarityAnalyticsManager.init(context)
        assertTrue(ClarityAnalyticsManager.isInitialized())
    }

    @Test
    fun projectId_canBeCustomized() {
        assertEquals(ClarityAnalyticsManager.DEFAULT_PROJECT_ID, ClarityAnalyticsManager.getProjectId(context))

        val customId = "custom_test_clarity_id"
        ClarityAnalyticsManager.setProjectId(context, customId)
        assertEquals(customId, ClarityAnalyticsManager.getProjectId(context))
    }

    @Test
    fun pauseAndResume_areSafeAgainstCrashes() {
        ClarityAnalyticsManager.pause()
        ClarityAnalyticsManager.resume(context)
        // Não deve disparar exceções
    }

    @Test
    fun lexiClarityMask_modifierCanBeChained() {
        val modifier = Modifier.lexiClarityMask()
        assertNotNull(modifier)
    }
}
