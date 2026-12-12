package com.example.chat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PluginRegistry
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.data.security.SecretCipher
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecurityAndPrivacyE11Test {

    @Test
    fun `native mode blocks cloud fallback and OCR by default unless allowCloudFallbackInNative is true`() = runBlocking {
        val llm = LLMManager()
        val strictOffline = LLMConfig(
            provider = LLMProvider.NATIVE,
            geminiApiKey = "AIzaSyFakeKeyForTest1234567890",
            allowCloudFallbackInNative = false
        )

        val orderStrict = llm.fallbackOrderFor(strictOffline.provider, strictOffline.allowCloudFallbackInNative)
        assertEquals(listOf(LlmBackend.ID_NATIVE), orderStrict)
        assertFalse(orderStrict.contains(LlmBackend.ID_GEMINI))

        val ocrBlocked = llm.performHandwritingOcr("iVBORw0KGgo=", strictOffline)
        assertTrue("Modo NATIVE sem opt-in não pode enviar imagem OCR para a nuvem", ocrBlocked.isFailure)
        assertTrue(ocrBlocked.exceptionOrNull()?.message.orEmpty().contains("Permitir nuvem como fallback"))

        val orderOptIn = llm.fallbackOrderFor(LLMProvider.NATIVE, allowCloudFallbackInNative = true)
        assertEquals(listOf(LlmBackend.ID_NATIVE, LlmBackend.ID_GEMINI), orderOptIn)
    }

    @Test
    fun `SecretCipher preserves round-trip and reads legacy plaintext values transparently`() {
        val secret = "AIzaSyExampleSecretKey999"
        val encrypted = SecretCipher.encrypt(secret)
        assertEquals(secret, SecretCipher.decrypt(encrypted))
        assertEquals("legacy-plain-key", SecretCipher.decrypt("legacy-plain-key"))
        assertEquals("", SecretCipher.encrypt(""))
        assertEquals("", SecretCipher.decrypt(""))
        assertFalse(SecretCipher.isEncrypted("legacy-plain-key"))
        assertTrue(SecretCipher.isEncrypted("enc_v1:abc:def"))
    }

    @Test
    fun `backup and network security configs exclude credential prefs and restrict cleartext to loopback`() {
        val backupRules = resolveAppFile("src/main/res/xml/backup_rules.xml").readText()
        assertTrue(backupRules.contains("lexicage_llm_prefs.xml"))
        assertTrue(backupRules.contains("lexicage_native_llm_prefs.xml"))
        assertTrue("backup_rules deve excluir lexicage_room.db", backupRules.contains("lexicage_room.db"))

        val extractionRules = resolveAppFile("src/main/res/xml/data_extraction_rules.xml").readText()
        assertTrue(extractionRules.contains("<cloud-backup>"))
        assertTrue(extractionRules.contains("<device-transfer>"))
        assertTrue(extractionRules.contains("lexicage_llm_prefs.xml"))
        assertTrue(extractionRules.contains("lexicage_native_llm_prefs.xml"))
        val cloudSection = extractionRules.substringAfter("<cloud-backup>").substringBefore("</cloud-backup>")
        val deviceTransferSection = extractionRules.substringAfter("<device-transfer>").substringBefore("</device-transfer>")
        assertTrue("cloud-backup deve excluir banco Room com historico", cloudSection.contains("lexicage_room.db"))
        assertFalse("device-transfer deve permitir migracao direta entre aparelhos", deviceTransferSection.contains("lexicage_room.db"))

        val networkConfig = resolveAppFile("src/main/res/xml/network_security_config.xml").readText()
        assertTrue(networkConfig.contains("""<base-config cleartextTrafficPermitted="false""""))
        assertTrue(networkConfig.contains(">localhost<"))
        assertTrue(networkConfig.contains(">127.0.0.1<"))
        assertTrue(networkConfig.contains(">10.0.2.2<"))

        val manifest = resolveAppFile("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:usesCleartextTraffic="false""""))
        assertTrue(manifest.contains("""android:networkSecurityConfig="@xml/network_security_config""""))
    }

    @Test
    fun `OpenAiCompatLlmBackend enforces https except loopback and rejects insecure complete calls`() = runBlocking {
        assertTrue(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("https://api.groq.com/openai/v1"))
        assertTrue(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://127.0.0.1:8080/v1"))
        assertTrue(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://localhost:11434/v1"))
        assertTrue(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://10.0.2.2:11434/v1"))
        assertFalse(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://api.example.com/v1"))
        assertFalse(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl(""))

        val backend = OpenAiCompatLlmBackend(OkHttpClient())
        val insecureCfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "http://api.example.com/v1",
            customApiKey = "test-key"
        )
        val result = backend.complete(
            LlmRequest(system = "test", turns = listOf("user" to "ciao")),
            insecureCfg
        )
        assertTrue(result is LlmResult.Fail)
        val fail = result as LlmResult.Fail
        assertTrue(fail.error is LlmError.Other)
        assertTrue((fail.error as LlmError.Other).message.contains("https://"))
    }

    @Test
    fun `PluginRegistry updateNotionWebhookUrl rejects non-https URLs and allows clearing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val registry = PluginRegistry.getInstance(context)

        registry.updateNotionWebhookUrl("https://hooks.notion.so/test")
        assertEquals("https://hooks.notion.so/test", registry.notionWebhookUrl.value)

        registry.updateNotionWebhookUrl("http://insecure.example.com/hook")
        assertEquals("https://hooks.notion.so/test", registry.notionWebhookUrl.value)

        registry.updateNotionWebhookUrl("")
        assertEquals("", registry.notionWebhookUrl.value)
    }

    @Test
    fun `VoiceToTextLemmaService avoids URL query key leak and Pareto dashboard has no CDN scripts`() {
        val voiceSource = resolveAppFile("src/main/java/com/example/speech/VoiceToTextLemmaService.kt").readText()
        assertFalse("Gemini key não deve ser passada via query string ?key=", voiceSource.contains("?key="))

        val paretoSource = resolveAppFile("src/main/java/com/example/ui/components/LexicalParetoRechartsDashboard.kt").readText()
        assertFalse("WebView local não deve carregar scripts externos de CDN", paretoSource.contains("unpkg.com"))
        assertTrue("WebView deve desabilitar allowFileAccess", paretoSource.contains("settings.allowFileAccess = false"))
        assertTrue("WebView deve desabilitar allowContentAccess", paretoSource.contains("settings.allowContentAccess = false"))
        assertTrue("JSON deve escapar tag script para prevenir XSS", paretoSource.contains(".replace(\"</\", \"<\\\\/\")"))
    }

    private fun resolveAppFile(relativeToApp: String): File {
        val direct = File(relativeToApp)
        if (direct.exists()) return direct
        val fromRoot = File("app", relativeToApp)
        if (fromRoot.exists()) return fromRoot
        error("Arquivo não encontrado para verificação de segurança: $relativeToApp")
    }
}
