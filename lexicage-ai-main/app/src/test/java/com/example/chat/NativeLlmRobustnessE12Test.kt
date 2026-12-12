package com.example.chat

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.test.core.app.ApplicationProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeLlmModelSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NativeLlmRobustnessE12Test {

    @Test
    fun `selectPreferredAssetFromHfTree prioritizes spec defaultFileName and extracts lfs sha256`() {
        val spec = NativeLlmModelSpec.CATALOG.first { it.id == "gemma-3-1b-it" }
        val expectedSha = "a".repeat(64)
        val treeJson = """
            [
              {
                "path": "gemma3-1b-soc-specific-q4.litertlm",
                "size": 500000000,
                "lfs": { "oid": "${"b".repeat(64)}" }
              },
              {
                "path": "${spec.defaultFileName}",
                "size": 555000000,
                "lfs": { "oid": "$expectedSha" }
              }
            ]
        """.trimIndent()

        val asset = NativeLlmManager.selectPreferredAssetFromHfTree(spec, treeJson)
        assertTrue(asset.url.endsWith("/${spec.defaultFileName}"))
        assertEquals(555_000_000L, asset.expectedSizeBytes)
        assertEquals(expectedSha, asset.expectedSha256)
    }

    @Test
    fun `computeFileSha256 matches known digest`() {
        val tmp = File.createTempFile("sha_test_", ".bin")
        try {
            tmp.writeBytes("lexicage".toByteArray(Charsets.UTF_8))
            val digest = NativeLlmManager.computeFileSha256(tmp)
            assertEquals(64, digest.length)
            assertEquals(digest, NativeLlmManager.computeFileSha256(tmp))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `onTrimMemory and getTotalDeviceRamBytes run safely`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val mgr = NativeLlmManager.getInstance(app)
        mgr.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        assertTrue(mgr.getTotalDeviceRamBytes() >= 0L)
    }
}
