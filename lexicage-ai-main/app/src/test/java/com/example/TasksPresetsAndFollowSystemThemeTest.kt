package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.tasks.BackgroundTaskCenter
import com.example.data.tasks.TaskState
import com.example.model.ThemeConfig
import com.example.ui.BaseViewModel
import com.example.ui.components.LexiModelPreset
import com.example.ui.components.ModelPresetAction
import com.example.ui.components.ModelPresetPreferences
import com.example.ui.components.NativeDownloadTaskReporter
import com.example.ui.components.NativeModelPresetCandidate
import com.example.ui.components.StoredModelPresetChoice
import com.example.ui.components.TaskProgressThrottle
import com.example.ui.components.detectActiveModelPreset
import com.example.ui.components.modelPresetSignatureAfter
import com.example.ui.components.nativeModelFitsDeviceRam
import com.example.ui.components.resolveGeminiPresetAnalysisModel
import com.example.ui.components.resolveModelPresetAction
import com.example.ui.components.resolveNativeModelPreset
import com.example.ui.theme.ThemeModePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Conclusão de P13/P15 + tema:
 * - limitador de progresso e importação local no sheet "Tarefas";
 * - presets do chip "Modelo ▾" (preset salvo + presets on-device reais por tamanho/RAM);
 * - "Seguir sistema" com temas claro/escuro escolhidos (padrão Cupertino Pure / Midnight).
 */
@RunWith(RobolectricTestRunner::class)
class TasksPresetsAndFollowSystemThemeTest {

    private val gemma = NativeModelPresetCandidate("gemma-3-1b-it", 555_000_000L)
    private val qwen = NativeModelPresetCandidate("qwen3-1.7b", 1_150_000_000L)

    /** Aparelho de "4 GB" (o sistema reporta ~3,6 GB em totalMem). */
    private val ram4Gb = 3_600_000_000L

    /** Aparelho de "8 GB" (~7,4 GB em totalMem). */
    private val ram8Gb = 7_400_000_000L

    // ---------- Central de tarefas ----------

    @Test
    fun taskProgressThrottle_limitaA4PorSegundoPorTarefa() {
        var now = 1_000L
        val throttle = TaskProgressThrottle(minIntervalMs = 250L, clock = { now })
        assertTrue(throttle.tryAcquire("a"))
        now += 100L
        assertFalse(throttle.tryAcquire("a"))
        // Tarefas diferentes não competem entre si.
        assertTrue(throttle.tryAcquire("b"))
        now += 150L
        assertTrue(throttle.tryAcquire("a"))
        // Atualização final (force) sempre passa.
        assertTrue(throttle.tryAcquire("a", force = true))
        throttle.reset("a")
        assertTrue(throttle.tryAcquire("a"))
    }

    @Test
    fun nativeImportFailure_viraFalhaNoSheetMesmoAposEspelhamentoCancelar() {
        val center = BackgroundTaskCenter()
        val modelId = "qwen3-1.7b"
        val taskId = BaseViewModel.nativeDownloadTaskId(modelId)

        // Espelhamento viu "não instalado" (falha de importação) e cancelou a tarefa.
        center.start(title = "Qwen3-1.7B", id = taskId, onCancel = {})
        center.cancel(taskId, invokeCallback = false)

        NativeDownloadTaskReporter.finishImport(center, modelId, success = false, message = "Arquivo inválido")
        val task = center.get(taskId)
        assertNotNull(task)
        assertEquals(TaskState.FAILED, task!!.state)
        assertEquals("Arquivo inválido", task.detail)
        assertEquals("Qwen3-1.7B", task.title)
        // Reimportar exige escolher o arquivo de novo: sem "tentar de novo".
        assertFalse(task.canRetry)
    }

    @Test
    fun nativeImportSuccess_concluiTarefaEmExecucao() {
        val center = BackgroundTaskCenter()
        val modelId = "gemma-3-1b-it"
        val taskId = BaseViewModel.nativeDownloadTaskId(modelId)
        center.start(title = "Gemma", id = taskId)
        NativeDownloadTaskReporter.finishImport(center, modelId, success = true, message = "Importado e ativado!")
        assertEquals(TaskState.DONE, center.get(taskId)!!.state)
    }

    @Test
    fun taskIds_saoEstaveis() {
        assertEquals("document-import:aula.pdf", BaseViewModel.documentImportTaskId(" aula.pdf "))
        assertEquals(
            BaseViewModel.textImportTaskId("Texto", "ciao"),
            BaseViewModel.textImportTaskId("Texto", "ciao")
        )
        assertEquals("word-card-enrich:it:casa", BaseViewModel.wordCardEnrichmentTaskId("IT", " Casa "))
    }

    // ---------- Presets: Gemini ----------

    @Test
    fun geminiQualidadeSemPro_continuaMarcadaPeloPresetSalvo() {
        val config = LLMConfig(provider = LLMProvider.GEMINI, geminiSelectedModel = "gemini-2.5-flash")
        val action = resolveModelPresetAction(
            LexiModelPreset.QUALITY,
            config,
            availableGeminiModels = listOf("gemini-2.5-flash")
        )
        assertEquals(ModelPresetAction.SelectGeminiModel("gemini-2.5-flash"), action)
        val choice = StoredModelPresetChoice(
            provider = LLMProvider.GEMINI,
            preset = LexiModelPreset.QUALITY,
            signature = modelPresetSignatureAfter(action!!, config)
        )

        assertEquals(LexiModelPreset.QUALITY, detectActiveModelPreset(config, choice))
        // Sem valor salvo: inferência pelo id do modelo.
        assertEquals(LexiModelPreset.BALANCED, detectActiveModelPreset(config, null))
        // Modelo trocado à mão: o preset salvo deixa de valer.
        assertEquals(
            LexiModelPreset.FAST,
            detectActiveModelPreset(config.copy(geminiSelectedModel = "gemini-2.5-flash-lite"), choice)
        )
        // Preset salvo de outro provedor é ignorado.
        assertNull(detectActiveModelPreset(config.copy(provider = LLMProvider.OLLAMA), choice))
    }

    @Test
    fun geminiPresets_modeloDeAnalise() {
        assertEquals("gemini-2.5-flash-lite", resolveGeminiPresetAnalysisModel(LexiModelPreset.FAST))
        assertEquals("gemini-2.5-flash-lite", resolveGeminiPresetAnalysisModel(LexiModelPreset.BALANCED))
        assertEquals("gemini-2.5-flash", resolveGeminiPresetAnalysisModel(LexiModelPreset.QUALITY))
    }

    @Test
    fun modelPresetPreferences_persisteEscolhaPorProvedor() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val choice = StoredModelPresetChoice(LLMProvider.GEMINI, LexiModelPreset.QUALITY, "gemini-2.5-flash")
        assertEquals(choice, ModelPresetPreferences.decode(LLMProvider.GEMINI, ModelPresetPreferences.encode(choice)))
        assertNull(ModelPresetPreferences.decode(LLMProvider.GEMINI, "NAO_EXISTE|x"))
        assertNull(ModelPresetPreferences.decode(LLMProvider.GEMINI, null))

        ModelPresetPreferences.save(context, choice)
        assertEquals(choice, ModelPresetPreferences.load(context, LLMProvider.GEMINI))
        assertNull(ModelPresetPreferences.load(context, LLMProvider.NATIVE))
    }

    // ---------- Presets: on-device ----------

    @Test
    fun nativePresets_escolhemPorTamanhoERamDoAparelho() {
        val installed = listOf(qwen, gemma)

        val fast = resolveNativeModelPreset(LexiModelPreset.FAST, installed, ram8Gb)!!
        assertEquals("gemma-3-1b-it", fast.modelId)
        assertEquals(false, fast.phase2Enabled)

        assertEquals("qwen3-1.7b", resolveNativeModelPreset(LexiModelPreset.BALANCED, installed, ram8Gb)!!.modelId)
        assertEquals("qwen3-1.7b", resolveNativeModelPreset(LexiModelPreset.QUALITY, installed, ram8Gb)!!.modelId)
        assertNull(resolveNativeModelPreset(LexiModelPreset.QUALITY, installed, ram8Gb)!!.phase2Enabled)

        // 4 GB: o 1.7B não cabe; Qualidade fica no maior que cabe.
        assertTrue(nativeModelFitsDeviceRam(gemma.sizeBytes, ram4Gb))
        assertFalse(nativeModelFitsDeviceRam(qwen.sizeBytes, ram4Gb))
        assertEquals("gemma-3-1b-it", resolveNativeModelPreset(LexiModelPreset.QUALITY, installed, ram4Gb)!!.modelId)

        // RAM desconhecida não bloqueia; sem modelo instalado não há ação.
        assertEquals("qwen3-1.7b", resolveNativeModelPreset(LexiModelPreset.QUALITY, installed, 0L)!!.modelId)
        assertNull(resolveNativeModelPreset(LexiModelPreset.FAST, emptyList(), ram8Gb))
        assertNull(resolveModelPresetAction(LexiModelPreset.FAST, LLMConfig(provider = LLMProvider.NATIVE)))
        assertEquals(
            ModelPresetAction.ActivateNativeModel("gemma-3-1b-it", phase2Enabled = false),
            resolveModelPresetAction(
                LexiModelPreset.FAST,
                LLMConfig(provider = LLMProvider.NATIVE),
                nativeInstalledModels = installed,
                totalDeviceRamBytes = ram8Gb
            )
        )
    }

    @Test
    fun nativePresets_deteccaoPorInferenciaEPorPresetSalvo() {
        val installed = listOf(gemma, qwen)
        val config = LLMConfig(provider = LLMProvider.NATIVE, onDevicePhase2Enabled = false)

        assertEquals(
            LexiModelPreset.FAST,
            detectActiveModelPreset(config, null, "gemma-3-1b-it", installed, ram8Gb)
        )
        // Fase 2 ligada: não é mais "Rápido".
        assertNull(
            detectActiveModelPreset(config.copy(onDevicePhase2Enabled = true), null, "gemma-3-1b-it", installed, ram8Gb)
        )
        assertEquals(
            LexiModelPreset.BALANCED,
            detectActiveModelPreset(config, null, "qwen3-1.7b", installed, ram8Gb)
        )

        val quality = resolveNativeModelPreset(LexiModelPreset.QUALITY, installed, ram8Gb)!!
        val choice = StoredModelPresetChoice(
            provider = LLMProvider.NATIVE,
            preset = LexiModelPreset.QUALITY,
            signature = modelPresetSignatureAfter(quality, config)
        )
        assertEquals(
            LexiModelPreset.QUALITY,
            detectActiveModelPreset(config, choice, "qwen3-1.7b", installed, ram8Gb)
        )
        // Outro modelo ativado depois: volta à inferência.
        assertEquals(
            LexiModelPreset.FAST,
            detectActiveModelPreset(config, choice, "gemma-3-1b-it", installed, ram8Gb)
        )
    }

    // ---------- Tema: "Seguir sistema" ----------

    @Test
    fun followSystem_padroesEEscolhasPorPolaridade() {
        assertEquals("Cupertino Pure", ThemeConfig.resolveFollowSystem(null, null, systemInDarkTheme = false).themeName)
        assertEquals("Midnight Obsidian", ThemeConfig.resolveFollowSystem(null, null, systemInDarkTheme = true).themeName)

        val light = ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON
        val dark = ThemeConfig.ESPRESSO_DARK_JSON
        assertEquals("Pergaminho & Âmbar", ThemeConfig.resolveFollowSystem(light, dark, false).themeName)
        assertEquals("Espresso Dark", ThemeConfig.resolveFollowSystem(light, dark, true).themeName)

        // Escolha com polaridade errada ou JSON inválido cai no padrão.
        assertEquals("Midnight Obsidian", ThemeConfig.resolveFollowSystem(null, light, true).themeName)
        assertEquals("Cupertino Pure", ThemeConfig.resolveFollowSystem("{lixo", null, false).themeName)

        // Os 7 temas oficiais continuam disponíveis e com a própria polaridade.
        assertEquals(7, ThemeConfig.OFFICIAL_THEME_JSONS.size)
        listOf("Cupertino Pure", "Pergaminho & Âmbar", "Sálvia Nórdico").forEach { name ->
            assertFalse(ThemeConfig.officialThemeByName(name)!!.isDark)
        }
        listOf("Espresso Dark", "Midnight Obsidian", "Floresta Nórdica", "Agent Dark").forEach { name ->
            assertTrue(ThemeConfig.officialThemeByName(name)!!.isDark)
        }
        assertNull(ThemeConfig.officialThemeByName("Inexistente"))
    }

    @Test
    fun themeModePreferences_persisteModoEEscolhas() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(ThemeModePreferences.PREFS_NAME, Context.MODE_PRIVATE)
        fun clear() {
            prefs.edit()
                .remove(ThemeModePreferences.KEY_FOLLOW_SYSTEM)
                .remove(ThemeModePreferences.KEY_LIGHT_THEME_JSON)
                .remove(ThemeModePreferences.KEY_DARK_THEME_JSON)
                .commit()
            ThemeModePreferences.resetForTests()
        }
        clear()
        try {
            val flow = ThemeModePreferences.observe(context)
            assertFalse(flow.value.followSystem)

            ThemeModePreferences.rememberThemeForPolarity(
                context,
                ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON)
            )
            ThemeModePreferences.setFollowSystem(context, true)
            assertTrue(flow.value.followSystem)
            assertEquals("Floresta Nórdica", flow.value.resolve(systemInDarkTheme = true).themeName)
            assertEquals("Cupertino Pure", flow.value.resolve(systemInDarkTheme = false).themeName)

            // Sobrevive ao descarte do estado em memória (relê do disco).
            ThemeModePreferences.resetForTests()
            val reloaded = ThemeModePreferences.load(context)
            assertTrue(reloaded.followSystem)
            assertEquals("Floresta Nórdica", reloaded.darkTheme.themeName)
        } finally {
            clear()
        }
    }
}
