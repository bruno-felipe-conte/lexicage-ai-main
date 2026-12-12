package com.example.ui.perf

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Observa [PointerEventType.Press] na passagem [PointerEventPass.Initial] sem consumir o gesto,
 * antecipando trabalho (ex.: pré-aquecimento de áudio TTS) ~80–130ms antes do `Release` (E41 / RF-82).
 */
fun Modifier.intentPrefetch(
    key: Any?,
    enabled: Boolean = true,
    onPrefetch: () -> Unit
): Modifier = composed {
    val currentOnPrefetch by rememberUpdatedState(onPrefetch)
    if (!enabled) return@composed this
    this.pointerInput(key, enabled) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) {
                    currentOnPrefetch()
                }
            }
        }
    }
}
