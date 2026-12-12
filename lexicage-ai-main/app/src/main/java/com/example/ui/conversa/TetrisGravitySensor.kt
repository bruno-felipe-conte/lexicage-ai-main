package com.example.ui.conversa

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.channels.Channel

/**
 * Conecta o preenchimento líquido do Vocab Tetris ao vetor de gravidade real do dispositivo
 * (`Sensor.TYPE_GRAVITY` com fallback para `Sensor.TYPE_ACCELEROMETER`) usando ciclo de vida
 * seguro (`ON_RESUME` / `ON_PAUSE` / `onDispose`) e zero recomposição por frame quando lido apenas
 * dentro do `Canvas` (E66 / RF-226, RF-227, RNF-71).
 */
@Composable
fun rememberTetrisLiquidState(
    enabled: Boolean,
    reducedMotion: Boolean
): State<GravityLiquidState> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val liquidState = remember { mutableStateOf(GravityLiquidState.STATIC_DOWN) }
    val simulator = remember { LiquidSloshSimulator() }
    val wakeDecayChannel = remember { Channel<Unit>(Channel.CONFLATED) }

    val active = enabled && !reducedMotion

    LaunchedEffect(active) {
        if (!active) {
            liquidState.value = simulator.reset()
            return@LaunchedEffect
        }
        for (signal in wakeDecayChannel) {
            var lastNanos = 0L
            while (active && !simulator.isSettled()) {
                val frameNanos = withFrameNanos { it }
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    liquidState.value = simulator.stepDecay(dtSeconds = dt, reducedMotion = false)
                }
                lastNanos = frameNanos
            }
        }
    }

    DisposableEffect(active, context, lifecycleOwner) {
        if (!active) {
            liquidState.value = simulator.reset()
            return@DisposableEffect onDispose {}
        }

        val sensorManager = runCatching {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        }.getOrNull()
        val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || gravitySensor == null) {
            liquidState.value = simulator.reset()
            return@DisposableEffect onDispose {}
        }

        var lastTimestampNs = 0L
        var lastStableX = 0f
        var lastStableY = 1f
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 2) return
                val nowNs = event.timestamp
                val dt = if (lastTimestampNs > 0L && nowNs > lastTimestampNs) {
                    ((nowNs - lastTimestampNs) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
                } else {
                    0.016f
                }
                lastTimestampNs = nowNs

                val rotation = readSafeDisplayRotation(context)
                val (sx, sy) = mapSensorGravityToScreenDown(
                    ax = event.values[0],
                    ay = event.values[1],
                    displayRotation = rotation,
                    fallbackDownX = lastStableX,
                    fallbackDownY = lastStableY
                )
                lastStableX = sx
                lastStableY = sy

                val next = simulator.onGravitySample(
                    screenDownX = sx,
                    screenDownY = sy,
                    dtSeconds = dt,
                    reducedMotion = false
                )
                liquidState.value = next
                if (!simulator.isSettled()) {
                    wakeDecayChannel.trySend(Unit)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerIfNeeded() {
            if (!registered) {
                lastTimestampNs = 0L
                registered = runCatching {
                    sensorManager.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_GAME)
                }.getOrDefault(false)
            }
        }

        fun unregisterIfNeeded() {
            if (registered) {
                runCatching { sensorManager.unregisterListener(listener) }
                registered = false
            }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerIfNeeded()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerIfNeeded()
                Lifecycle.Event.ON_PAUSE -> unregisterIfNeeded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterIfNeeded()
        }
    }

    return liquidState
}

@Suppress("DEPRECATION")
private fun readSafeDisplayRotation(context: Context): Int = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display?.rotation
    } else {
        null
    } ?: (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation
    ?: Surface.ROTATION_0
}.getOrDefault(Surface.ROTATION_0)
