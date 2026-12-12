package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PluginRegistry
import com.example.data.connectors.GoogleDocsApiClient
import com.example.model.LemmaItem
import com.example.model.Tier
import com.example.ui.screens.hasRegisteredPluginWorkspace
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoogleDocsConnectorE22Test {

    @Test
    fun extractDocumentId_parsesUrlsAndPureIdsWhileRejectingTraversal() {
        assertEquals(
            "1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms",
            GoogleDocsApiClient.extractDocumentId(
                "https://docs.google.com/document/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms/edit?usp=sharing"
            )
        )
        assertEquals(
            "1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms",
            GoogleDocsApiClient.extractDocumentId(
                "https://docs.google.com/document/u/0/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms/edit"
            )
        )
        assertEquals(
            "abcDEF_12345-67890",
            GoogleDocsApiClient.extractDocumentId("abcDEF_12345-67890")
        )
        // Rejeita path traversal, hosts arbitrários e IDs curtos
        assertNull(GoogleDocsApiClient.extractDocumentId("../../etc/passwd"))
        assertNull(GoogleDocsApiClient.extractDocumentId("https://evil.example.com/d/123456789012"))
        assertNull(GoogleDocsApiClient.extractDocumentId("short"))
    }

    @Test
    fun fetchDocument_readsMultiTabContentAndRetries429WithBackoff() = runBlocking {
        var calls = 0
        val delays = mutableListOf<Long>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                calls++
                val req = chain.request()
                assertTrue(req.url.toString().contains("includeTabsContent=true"))
                assertEquals("Bearer ya29.test-token", req.header("Authorization"))
                if (calls == 1) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(429)
                        .message("Too Many Requests")
                        .header("Retry-After", "1")
                        .body("""{"error":{"message":"Quota exceeded"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val docJson = """
                        {
                          "documentId": "doc1234567890",
                          "title": "Appunti di Italiano",
                          "revisionId": "rev_42",
                          "tabs": [
                            {
                              "tabProperties": { "title": "Capitolo 1" },
                              "documentTab": {
                                "body": {
                                  "content": [
                                    { "paragraph": { "elements": [ { "textRun": { "content": "Nel palazzo regnava il silenzio.\n" } } ] } }
                                  ]
                                }
                              },
                              "childTabs": [
                                {
                                  "tabProperties": { "title": "Note" },
                                  "documentTab": {
                                    "body": {
                                      "content": [
                                        { "paragraph": { "elements": [ { "textRun": { "content": "Parola chiave: silenzio.\n" } } ] } }
                                      ]
                                    }
                                  }
                                }
                              ]
                            }
                          ]
                        }
                    """.trimIndent()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(docJson.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val api = GoogleDocsApiClient(
            client = client,
            delayFn = { delays.add(it) },
            jitterMsProvider = { 0L }
        )

        val res = api.fetchDocument("doc1234567890", "ya29.test-token")
        assertTrue("Esperava sucesso após retry 429, obteve $res", res.isSuccess)
        val doc = res.getOrThrow()
        assertEquals("Appunti di Italiano", doc.title)
        assertEquals("rev_42", doc.revisionId)
        assertEquals(2, doc.tabCount)
        assertTrue(doc.plainText.contains("Nel palazzo regnava il silenzio."))
        assertTrue(doc.plainText.contains("Parola chiave: silenzio."))
        assertEquals(2, calls)
        assertEquals(listOf(1_000L), delays)
    }

    @Test
    fun createAndPopulateVocabularyDoc_callsCreateThenBatchUpdateWithWriteControl() = runBlocking {
        val capturedBodies = mutableListOf<Pair<String, String>>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val buffer = okio.Buffer()
                req.body?.writeTo(buffer)
                val bodyStr = buffer.readUtf8()
                capturedBodies.add(req.url.encodedPath to bodyStr)

                if (req.url.encodedPath == "/v1/documents") {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"documentId":"createdDoc_99999","title":"Meu Léxico","revisionId":"rev_init_1"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"documentId":"createdDoc_99999","replies":[]}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val api = GoogleDocsApiClient(client = client, delayFn = {})
        val lemmas = listOf(
            LemmaItem(
                id = "lem_1",
                lemma = "silenzio",
                pos = "Substantivo",
                translation = "silêncio",
                textShare = 2.0,
                globalUtility = 80,
                priorityScore = 50.0,
                tier = Tier.ESSENTIAL,
                retentionState = 2,
                variations = emptyList(),
                exampleSentence = "Nel palazzo regnava il silenzio."
            )
        )

        val res = api.createAndPopulateVocabularyDoc("Meu Léxico", lemmas, "ya29.token")
        assertTrue(res.isSuccess)
        val exported = res.getOrThrow()
        assertEquals("createdDoc_99999", exported.documentId)
        assertEquals("https://docs.google.com/document/d/createdDoc_99999/edit", exported.webUrl)
        assertEquals(1, exported.lemmasExported)

        assertEquals(2, capturedBodies.size)
        assertEquals("/v1/documents", capturedBodies[0].first)
        assertEquals("/v1/documents/createdDoc_99999:batchUpdate", capturedBodies[1].first)

        val batchJson = JSONObject(capturedBodies[1].second)
        assertEquals("rev_init_1", batchJson.getJSONObject("writeControl").getString("requiredRevisionId"))
        val requests = batchJson.getJSONArray("requests")
        assertEquals(2, requests.length())
        assertTrue(requests.getJSONObject(0).getJSONObject("insertText").getString("text").contains("silenzio"))
        assertEquals("bold,fontSize", requests.getJSONObject(1).getJSONObject("updateTextStyle").getString("fields"))
    }

    @Test
    fun pluginRegistry_registersGoogleDocsPluginAndPersistsToken() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("gdocs_test_${System.nanoTime()}", Context.MODE_PRIVATE)
        val registry = PluginRegistry(context, prefsOverride = prefs)

        assertNotNull(PluginRegistry.catalogById[PluginRegistry.PLUGIN_GOOGLE_DOCS])
        assertTrue(hasRegisteredPluginWorkspace(PluginRegistry.PLUGIN_GOOGLE_DOCS))

        registry.updateGoogleDocsAccessToken("ya29.secret-oauth-token")
        assertEquals("ya29.secret-oauth-token", registry.googleDocsAccessToken.value)

        registry.updateGoogleDocsAccessToken("")
        assertEquals("", registry.googleDocsAccessToken.value)
    }

    @Test
    fun playServicesAuthProvider_buildsDriveFileScopeRequestAndHandlesCancelledIntent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val provider = com.example.data.connectors.PlayServicesGoogleDocsAuthProvider(
            context = context,
            cachedTokenProvider = { "  ya29.cached-token  " }
        )

        assertEquals("ya29.cached-token", provider.getAccessToken())

        val authReq = provider.buildAuthorizationRequest()
        assertEquals(1, authReq.requestedScopes.size)
        assertEquals(
            GoogleDocsApiClient.GOOGLE_DOCS_SCOPE_DRIVE_FILE,
            authReq.requestedScopes.first().scopeUri
        )

        val cancelled = provider.parseActivityResult(null)
        assertTrue(cancelled is com.example.data.connectors.GoogleDocsOAuthOutcome.Failed)
    }
}
