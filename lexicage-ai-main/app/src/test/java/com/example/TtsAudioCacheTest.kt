package com.example

import com.example.data.audio.TtsAudioCache
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class TtsAudioCacheTest {

    private lateinit var tempDir: File
    private lateinit var cache: TtsAudioCache

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("tts_cache_test").toFile()
        // Limite pequeno para teste: 1000 bytes
        cache = TtsAudioCache(tempDir, maxSizeBytes = 1000L)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun testKeyGenerationIsDeterministic() {
        val key1 = TtsAudioCache.computeKey("Buongiorno mondo", 1.0f, 1.0f)
        val key2 = TtsAudioCache.computeKey("Buongiorno mondo", 1.0f, 1.0f)
        val keyDiff = TtsAudioCache.computeKey("Buonasera mondo", 1.0f, 1.0f)

        assertEquals(key1, key2)
        assertFalse(key1 == keyDiff)
        assertEquals(64, key1.length) // SHA-256 hex
    }

    @Test
    fun testSaveAndRetrieveAudio() {
        val key = TtsAudioCache.computeKey("Grazie mille")
        assertFalse(cache.hasAudio(key))
        assertNull(cache.getAudio(key))

        val fakeBytes = ByteArray(200) { 0x42.toByte() }
        cache.saveAudio(key, fakeBytes)

        assertTrue(cache.hasAudio(key))
        val file = cache.getAudio(key)
        assertNotNull(file)
        assertEquals(200L, file!!.length())
    }

    @Test
    fun testLruEvictionWhenLimitExceeded() {
        val fakeBytes400 = ByteArray(400) { 1 }

        val keyA = TtsAudioCache.computeKey("frase A")
        val keyB = TtsAudioCache.computeKey("frase B")
        val keyC = TtsAudioCache.computeKey("frase C")

        cache.saveAudio(keyA, fakeBytes400)
        Thread.sleep(25)
        cache.saveAudio(keyB, fakeBytes400)
        assertEquals(800L, cache.currentSizeBytes())

        Thread.sleep(25)
        // Salvar keyC (400 bytes) excede 1000 bytes (800 + 400 = 1200 > 1000).
        // Deve evictar keyA (mais antigo).
        cache.saveAudio(keyC, fakeBytes400)

        assertTrue(cache.currentSizeBytes() <= 1000L)
        assertFalse("Key A should have been evicted", cache.hasAudio(keyA))
        assertTrue("Key B should remain", cache.hasAudio(keyB))
        assertTrue("Key C should be present", cache.hasAudio(keyC))
    }
}
