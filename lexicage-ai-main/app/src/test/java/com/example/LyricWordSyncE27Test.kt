package com.example

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.LyricTimedToken
import com.example.data.LyricTrackSample
import com.example.data.PluginRegistry
import com.example.data.plugins.LyricSyncManager
import com.example.model.ThemeConfig
import com.example.ui.screens.plugins.LyricWordSyncWorkspace
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LyricWordSyncE27Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parseLrc_extractsMonotonicTimestampsFromStandardLrcFormat() {
        val lrc = """
            [00:02.50] Nel mezzo del cammin
            [00:05.80] di nostra vita
        """.trimIndent()

        val tokens = LyricSyncManager.parseLrc(lrc)
        assertEquals(7, tokens.size)

        assertEquals("Nel", tokens[0].w)
        assertEquals(2.5, tokens[0].t, 0.05)

        assertEquals("mezzo", tokens[1].w)
        assertTrue(tokens[1].t > tokens[0].t)

        assertEquals("di", tokens[4].w)
        assertEquals(5.8, tokens[4].t, 0.05)
    }

    @Test
    fun parseJsonWordTimestamps_supportsBothArrayAndWhisperSegmentsFormat() {
        // Formato array simples
        val jsonArray = """
            [
              {"w": "Dico", "t": 0.4, "blank": false},
              {"w": "buon giorno", "t": 1.1, "blank": true}
            ]
        """.trimIndent()
        val tokensArray = LyricSyncManager.parseJsonWordTimestamps(jsonArray)
        assertEquals(2, tokensArray.size)
        assertEquals("Dico", tokensArray[0].w)
        assertEquals(0.4, tokensArray[0].t, 0.01)
        assertTrue(tokensArray[1].blank)

        // Formato Whisper segments com words
        val jsonWhisper = """
            {
              "segments": [
                {
                  "words": [
                    {"word": "tempo", "start": 3.4},
                    {"word": "antico", "start": 4.1}
                  ]
                }
              ]
            }
        """.trimIndent()
        val tokensWhisper = LyricSyncManager.parseJsonWordTimestamps(jsonWhisper)
        assertEquals(2, tokensWhisper.size)
        assertEquals("tempo", tokensWhisper[0].w)
        assertEquals(3.4, tokensWhisper[0].t, 0.01)
    }

    @Test
    fun saveAndLoadUserTracks_persistsSafelyInFilesDirWithoutRoomMigrations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val track = LyricTrackSample(
            id = "test_custom_track_1",
            title = "Aria di San Lorenzo",
            artistOrSource = "Gravação Local",
            tokens = listOf(
                LyricTimedToken("Quando", 1.0, false),
                LyricTimedToken("scende", 2.0, true)
            ),
            audioUri = "content://media/external/audio/media/100"
        )

        LyricSyncManager.saveUserTrack(context, track)

        val loaded = LyricSyncManager.loadUserTracks(context)
        assertTrue("Deve conter a faixa salva", loaded.any { it.id == "test_custom_track_1" })
        val loadedTrack = loaded.first { it.id == "test_custom_track_1" }
        assertEquals("Aria di San Lorenzo", loadedTrack.title)
        assertEquals("content://media/external/audio/media/100", loadedTrack.audioUri)
        assertEquals(2, loadedTrack.tokens.size)
    }

    @Test
    fun pluginDescriptor_graduatesLyricWordSyncFromExperimental() {
        val descriptor = PluginRegistry.DEFAULT_CATALOG.firstOrNull { it.id == PluginRegistry.PLUGIN_LYRIC_SYNC }

        assertNotNull("Plugin Lyric Word Sync deve estar cadastrado", descriptor)
        assertEquals("2.0.0", descriptor!!.version)
        assertFalse("Lyric Word Sync deve estar graduado (isExperimental = false)", descriptor.isExperimental)
    }

    @Test
    fun workspaceUI_rendersRequiredControlsWithWcagTargets() {
        val bridge = LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LyricWordSyncWorkspace(
                    bridge = bridge,
                    currentTheme = ThemeConfig.Default
                )
            }
        }

        // Verifica renderização e alvos de toque >= 48dp
        composeRule.onNodeWithTag("button_import_lyric_track")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("button_lyric_play_pause")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithTag("button_toggle_auditory_cloze")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
    }
}
