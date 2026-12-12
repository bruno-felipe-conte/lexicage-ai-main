package com.example.ui.ux

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

enum class HapticStyle {
    LIGHT,
    MEDIUM,
    SUCCESS,
    ERROR,
    SELECTION
}

/**
 * Feedback tátil complementar respeitando a preferência do usuário e API levels Android (RF-94 / E43).
 */
object LexiHaptics {

    fun perform(view: View?, style: HapticStyle, enabled: Boolean) {
        if (!enabled || view == null) return
        val constant = resolveConstant(style)
        runCatching {
            view.performHapticFeedback(constant)
        }
    }

    internal fun resolveConstant(style: HapticStyle): Int = when (style) {
        HapticStyle.LIGHT -> HapticFeedbackConstants.CLOCK_TICK
        HapticStyle.SELECTION -> HapticFeedbackConstants.CLOCK_TICK
        HapticStyle.MEDIUM -> HapticFeedbackConstants.CONTEXT_CLICK
        HapticStyle.SUCCESS ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
        HapticStyle.ERROR ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
    }
}
