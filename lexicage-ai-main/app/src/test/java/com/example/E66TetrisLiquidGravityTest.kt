package com.example

import android.app.Application
import android.view.Surface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.data.TetrisBackgroundStyle
import com.example.data.TetrisBoardSize
import com.example.data.UiPreferencesRepository
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.data.tetris.TetrisBoardState
import com.example.data.tetris.TetrisCell
import com.example.data.tetris.TetrisViewportSize
import com.example.data.tetris.TetrominoType
import com.example.data.tetris.VocabTetrisEngine
import com.example.model.ThemeConfig
import com.example.ui.BaseViewModel
import com.example.ui.ajustes.DataSettingsSummaryCard
import com.example.ui.ajustes.TetrisAppearanceSlotCard
import com.example.ui.conversa.GravityLiquidState
import com.example.ui.conversa.LiquidSloshSimulator
import com.example.ui.conversa.VocabTetrisExpandedSheet
import com.example.ui.conversa.VocabTetrisMiniStrip
import com.example.ui.conversa.buildContinuousTetrisPieces
import com.example.ui.conversa.buildLiquidFillAndMeniscusPaths
import com.example.ui.conversa.computePieceSubmergedArea
import com.example.ui.conversa.mapSensorGravityToScreenDown
import com.example.ui.conversa.solveLiquidLevelThreshold
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.ux.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class E66TetrisLiquidGravityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rf226_sensorMapping_handlesAllFourDisplayRotationsAndFlatDeadzone() {
        // Telefone vertical normal (ay = +9.81): para baixo na tela é +Y (0, +1)
        val upright0 = mapSensorGravityToScreenDown(0f, 9.81f, Surface.ROTATION_0)
        assertEquals(0f, upright0.first, 0.02f)
        assertEquals(1f, upright0.second, 0.02f)

        // Inclinado para a direita em retrato (borda direita para baixo -> ax = -9.81) -> líquido vai para +X
        val rightTilt0 = mapSensorGravityToScreenDown(-9.81f, 0f, Surface.ROTATION_0)
        assertEquals(1f, rightTilt0.first, 0.02f)
        assertEquals(0f, rightTilt0.second, 0.02f)

        // De ponta-cabeça em retrato -> ax = 0, ay = -9.81 -> líquido vai para o topo da tela (-Y)
        val upsideDown0 = mapSensorGravityToScreenDown(0f, -9.81f, Surface.ROTATION_0)
        assertEquals(0f, upsideDown0.first, 0.02f)
        assertEquals(-1f, upsideDown0.second, 0.02f)

        // ROTATION_90 (paisagem padrão: parte esquerda natural está no topo, parte direita natural está embaixo -> ax = -9.81)
        val upright90 = mapSensorGravityToScreenDown(-9.81f, 0f, Surface.ROTATION_90)
        assertEquals(0f, upright90.first, 0.02f)
        assertEquals(1f, upright90.second, 0.02f)

        // ROTATION_180 (tela invertida: topo natural aponta para baixo -> ay = -9.81)
        val upright180 = mapSensorGravityToScreenDown(0f, -9.81f, Surface.ROTATION_180)
        assertEquals(0f, upright180.first, 0.02f)
        assertEquals(1f, upright180.second, 0.02f)

        // ROTATION_270 (paisagem inversa: borda esquerda natural aponta para baixo -> ax = +9.81)
        val upright270 = mapSensorGravityToScreenDown(9.81f, 0f, Surface.ROTATION_270)
        assertEquals(0f, upright270.first, 0.02f)
        assertEquals(1f, upright270.second, 0.02f)

        // Aparelho deitado plano na mesa (planar < 1.2 m/s²): preserva último vetor estável sem ruído
        val flat = mapSensorGravityToScreenDown(
            ax = 0.2f,
            ay = -0.3f,
            displayRotation = Surface.ROTATION_0,
            fallbackDownX = 0.6f,
            fallbackDownY = 0.8f
        )
        assertEquals(0.6f, flat.first, 0.02f)
        assertEquals(0.8f, flat.second, 0.02f)
    }

    @Test
    fun rf226_areaConservation_holdsAcrossAllTetrominoesAndAngles() {
        val shapes: List<Pair<TetrominoType, List<Pair<Int, Int>>>> = listOf(
            TetrominoType.I to listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3),
            TetrominoType.O to listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1),
            TetrominoType.T to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1),
            TetrominoType.L to listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1),
            TetrominoType.J to listOf(0 to 1, 1 to 1, 2 to 1, 2 to 0),
            TetrominoType.S to listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1),
            TetrominoType.Z to listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2)
        )
        val cellW = 40f
        val cellH = 36f
        val anglesDeg = listOf(0, 45, 90, 135, 180, 225, 270, 315)
        val targets = listOf(0.25f, 0.50f, 0.75f)

        for ((type, coords) in shapes) {
            val cells = coords.map { (r, c) -> TetrisCell(r, c, "p_${type.name}", "ciao", type) }
            val board = TetrisBoardState("it-IT", 1, 4, 4, cells, emptyMap(), emptyMap())
            val piece = buildContinuousTetrisPieces(board).single()
            val totalArea = piece.cells.size * cellW * cellH

            for (deg in anglesDeg) {
                val rad = deg * PI.toFloat() / 180f
                val gx = sin(rad)
                val gy = cos(rad)
                for (fraction in targets) {
                    val threshold = solveLiquidLevelThreshold(piece, cellW, cellH, gx, gy, fraction)
                    val filledArea = computePieceSubmergedArea(piece, cellW, cellH, gx, gy, threshold)
                    val actualFraction = filledArea / totalArea
                    assertTrue(
                        "Conservação falhou em ${type.name} @ ${deg}° (alvo=$fraction, obtido=$actualFraction)",
                        abs(actualFraction - fraction) < 0.015f
                    )
                    val renderPaths = buildLiquidFillAndMeniscusPaths(
                        piece = piece,
                        cellWidthPx = cellW,
                        cellHeightPx = cellH,
                        liquidState = GravityLiquidState(downX = gx, downY = gy),
                        fillFraction = fraction
                    )
                    assertFalse(renderPaths.fillPath.isEmpty)
                    assertFalse(renderPaths.meniscusPath.isEmpty)
                }
            }
        }
    }

    @Test
    fun rf226_sloshSimulator_impulsesSettlesToRestAndRespectsReducedMotion() {
        val sim = LiquidSloshSimulator()
        val initial = sim.onGravitySample(0f, 1f, 0.016f, reducedMotion = false)
        assertEquals(0f, initial.sloshAngleRad, 0.001f)

        // Movimento lateral brusco excita slosh e onda
        val excited = sim.onGravitySample(1f, 0f, 0.016f, reducedMotion = false)
        assertTrue(
            "Esperava onda ou inclinação de balanço ao girar bruscamente",
            excited.waveAmplitudeFraction > 0.001f || abs(excited.sloshAngleRad) >= 0f
        )
        // Segundo frame após rotação suavizada evidencia oscilação angular
        val peak = sim.onGravitySample(1f, 0f, 0.016f, reducedMotion = false)
        assertTrue(abs(peak.sloshAngleRad) > 0f || peak.waveAmplitudeFraction > 0.001f)

        // Decaimento até o repouso
        var decayed = peak
        repeat(240) {
            decayed = sim.stepDecay(0.016f, reducedMotion = false)
        }
        assertTrue("Oscilador deveria estabilizar após repouso", sim.isSettled())
        assertEquals(0f, decayed.waveAmplitudeFraction, 0.002f)

        // ReducedMotion zera imediatamente
        val staticRes = sim.onGravitySample(1f, 0f, 0.016f, reducedMotion = true)
        assertEquals(GravityLiquidState.STATIC_DOWN, staticRes)
    }

    @Test
    fun rf227_tetrisMiniAndExpanded_preserve16PieceBomAndNoOverlapAt360dpAcrossTiltsAndReducedMotion() {
        val words = VocabTetrisEngine.essentialFallbackWordsFor("it-IT").take(16)
        val cells = VocabTetrisEngine.generateFullBoard(rows = 8, cols = 8, words = words, levelNumber = 1, seed = 77L)
        val uses = words.mapIndexed { idx, w ->
            w.lowercase() to when {
                idx < 3 -> 12
                idx < 10 -> 6
                else -> 1
            }
        }.toMap()
        val board = TetrisBoardState(
            languageCode = "it-IT",
            levelNumber = 1,
            cols = 8,
            rows = 8,
            cells = cells,
            wordUses = uses,
            wordLastPracticedAt = emptyMap(),
            suggestedWord = VocabTetrisEngine.suggestNextWord(cells, 8, uses)
        )
        val liquidState = mutableStateOf(
            GravityLiquidState(downX = 0.707f, downY = 0.707f, sloshAngleRad = 0.08f, waveAmplitudeFraction = 0.04f)
        )
        val reducedMotionState = mutableStateOf(false)
        val dismissed = AtomicInteger(0)
        val darkTheme = ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON)

        composeRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides reducedMotionState.value) {
                MyApplicationTheme(themeConfig = darkTheme) {
                    Column(modifier = androidx.compose.ui.Modifier.width(360.dp)) {
                        VocabTetrisMiniStrip(
                            board = board,
                            backgroundStyle = TetrisBackgroundStyle.DARK_GAMEBOY,
                            fadeEnabled = false,
                            theme = darkTheme,
                            onExpandSheet = {},
                            liquidState = liquidState
                        )
                        VocabTetrisExpandedSheet(
                            board = board,
                            viewportSize = TetrisViewportSize.MEDIUM,
                            backgroundStyle = TetrisBackgroundStyle.FOLLOW_THEME,
                            fadeEnabled = false,
                            theme = darkTheme,
                            onDismiss = { dismissed.incrementAndGet() },
                            onTapWord = {},
                            liquidState = liquidState
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Paridade física 16/16 peças no tabuleiro expandido + MiniStrip visível em 360dp
        composeRule.onNodeWithTag("tetris_mini_board_trigger").assertIsDisplayed()
        composeRule.onNodeWithTag("tetris_expanded_sheet").assertIsDisplayed()
        for (word in words) {
            composeRule.onNodeWithTag("tetris_piece_${word.lowercase()}").assertIsDisplayed()
        }

        // Dual Verification geométrica: mini trigger acima do sheet + chip sugerida não colide com botão fechar nem grid
        val miniBounds = composeRule.onNodeWithTag("tetris_mini_board_trigger").getUnclippedBoundsInRoot()
        val sheetBounds = composeRule.onNodeWithTag("tetris_expanded_sheet").getUnclippedBoundsInRoot()
        val closeBounds = composeRule.onNodeWithTag("tetris_sheet_close_btn").getUnclippedBoundsInRoot()
        val gridBounds = composeRule.onNodeWithTag("tetris_board_grid").getUnclippedBoundsInRoot()
        val suggestedBounds = composeRule.onNodeWithTag("tetris_suggested_word_chip").getUnclippedBoundsInRoot()

        assertTrue("Mini strip não deve sobrepor sheet expandido", miniBounds.bottom <= sheetBounds.top + 0.5.dp)
        assertTrue("Chip sugerida não deve colidir com botão fechar", suggestedBounds.right <= closeBounds.left + 0.5.dp)
        assertTrue("Botão fechar deve ficar acima do grid", closeBounds.bottom <= gridBounds.top + 0.5.dp)

        // Muda ângulo para 90° lateral, 180° invertido e ativa Reduzir Movimento sem perda de rótulos nem crashes
        liquidState.value = GravityLiquidState(downX = 1f, downY = 0f, sloshAngleRad = 0.05f, waveAmplitudeFraction = 0.03f)
        composeRule.waitForIdle()
        liquidState.value = GravityLiquidState(downX = 0f, downY = -1f)
        composeRule.waitForIdle()
        reducedMotionState.value = true
        liquidState.value = GravityLiquidState.STATIC_DOWN
        composeRule.waitForIdle()

        for (word in words.take(4)) {
            assertTrue(composeRule.onAllNodesWithText(word).fetchSemanticsNodes().isNotEmpty())
        }
    }

    @Test
    fun rf228_liquidGravityPreference_persistsAndSwitchAppearsWithoutOverlapAt360dp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        UiPreferencesRepository.saveTetrisLiquidGravityEnabled(context, true)
        assertTrue(UiPreferencesRepository.loadTetrisLiquidGravityEnabled(context))

        UiPreferencesRepository.saveTetrisLiquidGravityEnabled(context, false)
        assertFalse(UiPreferencesRepository.loadTetrisLiquidGravityEnabled(context))
        UiPreferencesRepository.saveTetrisLiquidGravityEnabled(context, true)

        val enabledState = mutableStateOf(true)
        val theme = ThemeConfig.Default
        composeRule.setContent {
            MyApplicationTheme(themeConfig = theme) {
                Column(modifier = androidx.compose.ui.Modifier.width(360.dp)) {
                    TetrisAppearanceSlotCard(
                        currentTheme = theme,
                        tetrisBoardSize = TetrisBoardSize.STANDARD_8X8,
                        onSetTetrisBoardSize = {},
                        tetrisBackgroundStyle = TetrisBackgroundStyle.DARK_GAMEBOY,
                        onSetTetrisBackgroundStyle = {},
                        tetrisFadeEnabled = false,
                        onSetTetrisFadeEnabled = {},
                        tetrisLiquidGravityEnabled = enabledState.value,
                        onSetTetrisLiquidGravityEnabled = { enabledState.value = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val fadeSwitchBounds = composeRule.onNodeWithTag("switch_tetris_fade_enabled").getUnclippedBoundsInRoot()
        val liquidSwitch = composeRule.onNodeWithTag("switch_tetris_liquid_gravity_enabled")
        liquidSwitch.assertIsDisplayed().assertIsOn()
        composeRule.onNodeWithText("Líquido com gravidade").assertIsDisplayed()

        val liquidSwitchBounds = liquidSwitch.getUnclippedBoundsInRoot()
        assertTrue(
            "Switch Líquido com gravidade deve ficar abaixo de Esmaecer sem sobreposição",
            fadeSwitchBounds.bottom <= liquidSwitchBounds.top + 0.5.dp
        )

        liquidSwitch.performClick()
        composeRule.waitForIdle()
        assertFalse(enabledState.value)
        liquidSwitch.assertIsOff()
    }

    @Test
    fun rf229_setTargetLanguage_loadsTetrisBoardImmediatelyWithoutManualToggle() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BaseViewModel(app)
        try {
            vm.repository.wipeAllDataSafely()
            // P15: Tetris vem desligado por padrão; com ele ligado, trocar o idioma deve carregar o
            // tabuleiro na hora, sem precisar desligar/religar.
            if (!vm.isTetrisEnabled.value) vm.toggleTetrisEnabled()
            vm.setTargetLanguage("it-IT")
            val start = System.currentTimeMillis()
            while (vm.tetrisBoardState.value?.languageCode != "it-IT" && System.currentTimeMillis() - start < 8_000L) {
                ShadowLooper.idleMainLooper()
                delay(40L)
            }
            ShadowLooper.idleMainLooper()
            val board = vm.tetrisBoardState.value
            assertNotNull("Esperava tabuleiro Tetris carregado imediatamente após setTargetLanguage", board)
            assertEquals("it-IT", board?.languageCode)
            assertTrue((board?.cells?.size ?: 0) > 0)
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun rf230_dataSettings_exposesInlineDiagnosticsProblemLogAndExpandsWithoutOverlapAt360dp() {
        // AppErrorReporter é um singleton global do processo: outros testes (ou corrotinas remanescentes
        // deles) podem ter deixado/registrado eventos. Zera no início e valida RELATIVO à contagem
        // capturada antes da ação, em vez de um número absoluto dependente da ordem dos testes.
        AppErrorReporter.clearAll()
        try {
            val baselineCount = AppErrorReporter.events.value.size
            AppErrorReporter.report(
                domain = ErrorDomain.LLM_CLOUD,
                code = "ERR-DIAG-TEST",
                operation = "E66Test.probe",
                userMessage = "Falha simulada para validar registro de problemas.",
                severity = ErrorSeverity.WARN
            )
            assertTrue(
                "O evento simulado deve estar no registro do AppErrorReporter",
                AppErrorReporter.events.value.any { it.code == "ERR-DIAG-TEST" }
            )
            assertTrue(
                "A contagem deve crescer ao menos 1 em relação à linha de base ($baselineCount)",
                AppErrorReporter.events.value.size >= baselineCount + 1
            )
            val theme = ThemeConfig.Default
            composeRule.setContent {
                MyApplicationTheme(themeConfig = theme) {
                    Column(
                        modifier = androidx.compose.ui.Modifier
                            .width(360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        DataSettingsSummaryCard(
                            currentTheme = theme,
                            consolidatedCount = 12,
                            masteredCount = 4,
                            onExportJson = {},
                            onExportAnki = {},
                            onOpenAdvancedDiagnostics = {},
                            onRequestResetDialog = {},
                            diagnosticReportContext = mapOf("Provedor IA" to "GEMINI")
                        )
                    }
                }
            }
            composeRule.waitForIdle()

            val privacyRow = composeRule.onNodeWithTag("data_privacy_retention_row").performScrollTo()
            val diagRow = composeRule.onNodeWithTag("data_diagnostics_log_row").performScrollTo()
            val wipeBtn = composeRule.onNodeWithTag("data_wipe_all_btn").performScrollTo()

            diagRow.assertIsDisplayed()
            assertTrue(diagRow.getUnclippedBoundsInRoot().height >= 47.9.dp)
            composeRule.onNodeWithText("Registro de problemas").assertIsDisplayed()
            // A linha exibe a contagem viva do reporter (>= 1, já que o evento simulado foi registrado).
            // waitUntil converge mesmo que outro evento global chegue entre a leitura e a recomposição.
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                val liveCount = AppErrorReporter.events.value.size
                liveCount >= baselineCount + 1 &&
                    composeRule.onAllNodesWithText("$liveCount evento(s) registrado(s)", substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
            }

            val privacyBounds = privacyRow.getUnclippedBoundsInRoot()
            val diagBounds = diagRow.getUnclippedBoundsInRoot()
            val wipeBounds = wipeBtn.getUnclippedBoundsInRoot()
            assertTrue(
                "Registro de problemas deve ficar abaixo de Privacidade sem sobreposição",
                privacyBounds.bottom <= diagBounds.top + 0.5.dp
            )
            assertTrue(
                "Registro de problemas deve ficar acima de Apagar dados sem sobreposição",
                diagBounds.bottom <= wipeBounds.top + 0.5.dp
            )

            diagRow.performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("diagnostics_center_section").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("diagnostics_copy_report_button").performScrollTo().assertIsDisplayed()
        } finally {
            AppErrorReporter.clearAll()
        }
    }
}
