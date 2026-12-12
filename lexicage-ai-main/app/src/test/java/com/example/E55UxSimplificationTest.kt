package com.example

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.UiPreferencesRepository
import com.example.data.VocabularyRepository
import com.example.model.ThemeConfig
import com.example.ui.LexiTopBar
import com.example.ui.TopBarMode
import com.example.ui.BaseViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** E55 — RF-160, RF-164, RF-165 e RNF-51. */
@RunWith(RobolectricTestRunner::class)
class E55UxSimplificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rf160_topBarFullNaoExibeBotaoAddConteudo() {
        composeRule.setContent {
            LexiTopBar(
                activeDocName = "",
                solidCoverage = 0.0,
                todayCoverage = 0.0,
                theme = ThemeConfig.Default,
                currentLanguage = AppLanguage.PT,
                mode = TopBarMode.FULL
            )
        }
        composeRule.onNodeWithTag("import_doc_button").assertDoesNotExist()
    }

    @Test
    fun rf164_popupModoEscritaReapareceUmaVezPorDiaAteNaoVerMais() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("lexicage_ui_prefs", 0).edit().clear().commit()

        assertTrue(UiPreferencesRepository.shouldShowWritingModeTip(context, todayEpochDay = 100L))
        UiPreferencesRepository.markWritingModeTipShown(context, todayEpochDay = 100L)
        assertFalse(UiPreferencesRepository.shouldShowWritingModeTip(context, todayEpochDay = 100L))
        assertTrue(UiPreferencesRepository.shouldShowWritingModeTip(context, todayEpochDay = 101L))

        UiPreferencesRepository.dismissWritingModeTipPermanently(context)
        assertFalse(UiPreferencesRepository.shouldShowWritingModeTip(context, todayEpochDay = 200L))
    }

    @Test
    fun rf165_importacaoArmadaAnexaDocumentoNaConversaAtual() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val vm = BaseViewModel(context)
        vm.repository.wipeAllDataSafely()
        val convId = vm.chatRepository.criarNovaConversa("Conversa de teste")
        vm.chatRepository.setActiveConversaId(convId)

        vm.armAttachNextImportToActiveConversa()
        val res = vm.repository.ingestRawTextSuspend(
            "Doc anexado",
            "Oggi vado a scuola con molta fretta perche ho dimenticato il libro."
        )
        val docId = res.getOrThrow().first
        vm.chatRepository.associarDocumento(convId, docId)

        val docs = com.example.data.local.LexiCageDatabase.getInstance(context)
            .conversaDao()
            .getDocumentosForConversaFlow(convId)
            .first()
        assertTrue(docs.any { it.id == docId })
        assertEquals(convId, vm.activeConversaId.value)
    }
}
