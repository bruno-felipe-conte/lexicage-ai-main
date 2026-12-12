package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupCrypto
import com.example.data.backup.BackupPasswordRequiredException
import com.example.data.backup.LocalBackupManager
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmSettingsRepository
import com.example.data.llm.redactedHttpDetail
import com.example.data.privacy.PrivacyNotice
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fase 4 do relatório de análise completa (2026-12-12): segurança, LGPD e publicação.
 * - S1: corpo HTTP em log sai redigido e truncado.
 * - S2: detecção de provedor em nuvem para o aviso de terceiros.
 * - S3: backup cifrado por senha (AES-256-GCM + PBKDF2) — ida e volta, senha errada, envelope.
 * - S7: `clearSecrets` remove só as chaves, mantendo as demais preferências.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase4SegurancaLgpdTest {

    @Test
    fun s3_backupCryptoRoundTripAndWrongPassword() {
        val plain = """{"backupFormat":"lexicage_local_backup_v2","lemas":[{"id":"l1","lema":"casa"}]}"""
        val pwd = "segredo-forte".toCharArray()
        val envelope = BackupCrypto.encrypt(plain, pwd)

        assertTrue(BackupCrypto.isEncryptedEnvelope(envelope))
        assertFalse(BackupCrypto.isEncryptedEnvelope(plain))
        val root = JSONObject(envelope)
        assertEquals(BackupCrypto.ENCRYPTED_FORMAT, root.getString("backupFormat"))
        assertFalse("ciphertext não pode conter o texto em claro", envelope.contains("casa"))

        assertEquals(plain, BackupCrypto.decrypt(envelope, "segredo-forte".toCharArray()))

        var threw = false
        try {
            BackupCrypto.decrypt(envelope, "errada-errada".toCharArray())
        } catch (e: BackupPasswordRequiredException) {
            threw = true
        }
        assertTrue("senha errada deve lançar BackupPasswordRequiredException", threw)

        threw = false
        try {
            BackupCrypto.decrypt(envelope, null)
        } catch (e: BackupPasswordRequiredException) {
            threw = true
        }
        assertTrue("senha ausente deve lançar BackupPasswordRequiredException", threw)

        // Dois exports da mesma entrada geram salt/iv distintos (sem reuso de nonce).
        assertNotEquals(envelope, BackupCrypto.encrypt(plain, pwd))
    }

    @Test
    fun s3_importOfEncryptedBackupWithoutPasswordFailsWithTypedException() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val manager = LocalBackupManager(context)
        val plainJson = JSONObject().apply {
            put("backupFormat", LocalBackupManager.BACKUP_FORMAT_V2)
            put("schemaVersion", 17)
        }.toString()
        val envelope = BackupCrypto.encrypt(plainJson, "abcdef".toCharArray())

        val noPwd = manager.importBackupJsonMerge(envelope, password = null)
        assertTrue(noPwd.isFailure)
        assertTrue(noPwd.exceptionOrNull() is BackupPasswordRequiredException)

        val ok = manager.importBackupJsonMerge(envelope, password = "abcdef".toCharArray())
        assertTrue("backup cifrado vazio deve importar (0 itens) com a senha certa: ${ok.exceptionOrNull()}", ok.isSuccess)
    }

    @Test
    fun s1_httpDetailIsRedactedAndTruncatedBeforeLogging() {
        val leak = "{\"error\":\"invalid key AIzaSyA1234567890abcdefghijklmnop for Bearer sk-abcdefghijklmnopqrstuvwxyz\"}" +
            "x".repeat(600)
        val out = redactedHttpDetail(leak)
        assertFalse(out.contains("AIzaSyA1234567890"))
        assertFalse(out.contains("sk-abcdefghijklmnop"))
        assertTrue(out.length <= 240)
        assertEquals("", redactedHttpDetail(null))
    }

    @Test
    fun s2_cloudProviderDetectionDrivesInlinePrivacyNotice() {
        assertTrue(PrivacyNotice.isCloudProvider(LLMConfig(provider = LLMProvider.GEMINI)))
        assertTrue(PrivacyNotice.isCloudProvider(LLMConfig(provider = LLMProvider.CUSTOM_API)))
        assertFalse(PrivacyNotice.isCloudProvider(LLMConfig(provider = LLMProvider.NATIVE)))
        assertFalse(PrivacyNotice.isCloudProvider(LLMConfig(provider = LLMProvider.OLLAMA, ollamaBaseUrl = "http://127.0.0.1:11434")))
        assertTrue(PrivacyNotice.isCloudProvider(LLMConfig(provider = LLMProvider.OLLAMA, ollamaBaseUrl = "https://meu-servidor.exemplo:11434")))
        assertFalse(PrivacyNotice.isCloudProvider(null))
        assertTrue(PrivacyNotice.PRIVACY_POLICY_URL.startsWith("https://"))
    }

    @Test
    fun s7_clearSecretsRemovesOnlyApiKeys() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            geminiApiKey = "AIzaSyTESTKEY000000000000000000",
            customApiKey = "sk-testkey0000000000000000",
            customBaseUrl = "https://openrouter.ai/api/v1",
            customPrimaryModel = "meta-llama/llama-3.1-8b-instruct"
        )
        try {
            LlmSettingsRepository.save(context, cfg)
            val before = LlmSettingsRepository.load(context)!!
            assertEquals(cfg.customApiKey, before.customApiKey)

            LlmSettingsRepository.clearSecrets(context)
            val after = LlmSettingsRepository.load(context)!!
            assertEquals("", after.geminiApiKey)
            assertEquals("", after.customApiKey)
            assertEquals(LLMProvider.CUSTOM_API, after.provider)
            assertEquals("https://openrouter.ai/api/v1", after.customBaseUrl)
            assertEquals("meta-llama/llama-3.1-8b-instruct", after.customPrimaryModel)
        } finally {
            // SharedPreferences sobrevivem entre classes Robolectric no mesmo fork: não deixar
            // provedor/URL persistidos para os testes seguintes (E63 usa LLMManager(app)).
            context.getSharedPreferences("lexicage_llm_prefs", android.content.Context.MODE_PRIVATE)
                .edit().clear().commit()
        }
    }
}
