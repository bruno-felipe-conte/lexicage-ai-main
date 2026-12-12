package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E58GovernanceAndPolishTest {

    private fun resolveProjectRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (File(dir, "docs/mapa.json").exists()) return dir
            dir = dir.parentFile ?: return dir
        }
        return dir
    }

    @Test
    fun widgetDueCards_resolvesDistinctDayAndNightColors() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val dayCfg = Configuration(baseContext.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
        }
        val nightCfg = Configuration(baseContext.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
        val dayRes = baseContext.createConfigurationContext(dayCfg).resources
        val nightRes = baseContext.createConfigurationContext(nightCfg).resources

        val dayBg = dayRes.getColor(R.color.widget_due_cards_bg, null)
        val nightBg = nightRes.getColor(R.color.widget_due_cards_bg, null)
        assertNotEquals(dayBg, nightBg)

        val dayCount = dayRes.getColor(R.color.widget_due_cards_count, null)
        val nightCount = nightRes.getColor(R.color.widget_due_cards_count, null)
        assertNotEquals(dayCount, nightCount)
    }

    @Test
    fun projectMap_jsonAndMarkdownExistWithValidNodeReferences() {
        val root = resolveProjectRoot()
        val mapaJson = File(root, "docs/mapa.json")
        val mapaMd = File(root, "docs/MAPA.md")
        val verifier = File(root, "scripts/verificar-mapa.js")

        assertTrue(mapaJson.isFile)
        assertTrue(mapaMd.isFile)
        assertTrue(verifier.isFile)

        val parsed = JSONObject(mapaJson.readText())
        val nodes = parsed.getJSONArray("nodes")
        val edges = parsed.getJSONArray("edges")
        assertTrue(nodes.length() >= 35)
        assertTrue(edges.length() >= 40)

        val mdText = mapaMd.readText()
        val ids = mutableSetOf<String>()
        for (i in 0 until nodes.length()) {
            val n = nodes.getJSONObject(i)
            val id = n.getString("id")
            val relFile = n.getString("file")
            ids.add(id)
            assertTrue("Arquivo ausente no repositório: $relFile", File(root, relFile).isFile)
            assertTrue("Nó '$id' ausente em docs/MAPA.md", mdText.contains(id))
        }
        for (i in 0 until edges.length()) {
            val e = edges.getJSONObject(i)
            assertEquals(true, e.getString("from") in ids)
            assertEquals(true, e.getString("to") in ids)
        }
    }
}
