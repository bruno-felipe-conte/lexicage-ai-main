package com.example.data.backup

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Backup cifrado por senha mas senha ausente ou incorreta (S3 / LGPD). */
class BackupPasswordRequiredException(
    message: String = "Este backup está protegido por senha."
) : IllegalStateException(message)

/**
 * S3 (relatório 2026-12-12): proteção opcional do backup JSON por senha do usuário.
 *
 * Envelope: `{"backupFormat":"lexicage_backup_encrypted_v1","kdf":"PBKDF2WithHmacSHA256",
 *   "iterations":N,"salt":b64,"iv":b64,"ciphertext":b64}` — o ciphertext é o JSON do backup
 * (`lexicage_local_backup_v2`) cifrado com AES-256-GCM. A senha nunca é persistida pelo app.
 */
object BackupCrypto {
    const val ENCRYPTED_FORMAT = "lexicage_backup_encrypted_v1"
    const val MIN_PASSWORD_LENGTH = 6
    private const val KDF = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 150_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun isEncryptedEnvelope(jsonContent: String): Boolean {
        val trimmed = jsonContent.trim()
        if (!trimmed.startsWith("{")) return false
        return runCatching { JSONObject(trimmed).optString("backupFormat", "") == ENCRYPTED_FORMAT }
            .getOrDefault(false)
    }

    fun encrypt(plainJson: String, password: CharArray): String {
        require(password.size >= MIN_PASSWORD_LENGTH) { "A senha precisa ter pelo menos $MIN_PASSWORD_LENGTH caracteres." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("backupFormat", ENCRYPTED_FORMAT)
            put("kdf", KDF)
            put("iterations", ITERATIONS)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }.toString()
    }

    /** @throws BackupPasswordRequiredException quando a senha é nula/errada ou o envelope foi adulterado. */
    fun decrypt(envelopeJson: String, password: CharArray?): String {
        if (password == null || password.isEmpty()) throw BackupPasswordRequiredException()
        val root = JSONObject(envelopeJson)
        require(root.optString("backupFormat") == ENCRYPTED_FORMAT) { "Envelope de backup não reconhecido." }
        val iterations = root.optInt("iterations", ITERATIONS).coerceIn(10_000, 1_000_000)
        val salt = Base64.decode(root.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(root.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(root.getString("ciphertext"), Base64.NO_WRAP)
        val key = deriveKey(password, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val plain = try {
            cipher.doFinal(ciphertext)
        } catch (e: javax.crypto.AEADBadTagException) {
            throw BackupPasswordRequiredException("Senha incorreta ou arquivo de backup corrompido.")
        }
        return String(plain, Charsets.UTF_8)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance(KDF)
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
