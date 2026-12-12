package com.example.speech

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.TtsAudioCache
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpeechManagerAudioCacheIntegrationTest {

    @Test
    fun testSpeechManagerIntegratesAudioCacheAndMeasuresLatencyBelow100ms() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val speechManager = SpeechManager(app)

        val text = "Buongiorno, come stai oggi?"
        val rate = 1.0f
        val key = TtsAudioCache.computeKey(text, rate)

        // Inicialmente não está no cache
        val initialLatency = speechManager.measureCachedAudioLatencyMs(text, rate)
        assertTrue("Sem cache, a medição deve indicar ausência (-1)", initialLatency == -1L)

        // Simula cache salvo pelo pipeline TTS
        val sampleWavBytes = ByteArray(512) { 0x1A.toByte() }
        speechManager.audioCache.saveAudio(key, sampleWavBytes)

        assertTrue("Cache deve confirmar existência do áudio", speechManager.audioCache.hasAudio(key))
        val audioFile = speechManager.audioCache.getAudio(key)
        assertNotNull(audioFile)
        assertTrue(audioFile!!.exists())

        // Medição de latência com cache hit: deve ser estritamente < 100 ms (meta do DoD para BUR-04)
        val latencyMs = speechManager.measureCachedAudioLatencyMs(text, rate)
        assertTrue("A latência do cache deve ser não-negativa", latencyMs >= 0L)
        assertTrue("Latência de recuperação deve ser menor que 100ms (obtido: ${latencyMs}ms)", latencyMs < 100L)

        speechManager.destroy()
    }
}
