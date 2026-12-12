package com.example.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * D4: gera o Baseline Profile percorrendo o fluxo crítico inicial (abertura, lista de conversa e Ajustes).
 * Exige emulador ou dispositivo físico API 28+ (`./gradlew :app:generateBaselineProfile`).
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(
            packageName = "com.aistudio.lexicage.cxhwfm",
            includeInStartupProfile = true
        ) {
            pressHome()
            startActivityAndWait()

            device.wait(Until.hasObject(By.res("chat_composer_input")), 10_000)
            device.findObject(By.res("chat_message_list"))?.scroll(Direction.DOWN, 0.5f)
            device.findObject(By.res("tab_button_ajustes"))?.click()
            device.waitForIdle()
        }
    }
}