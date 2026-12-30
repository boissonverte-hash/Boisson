package app.depuis.data

import app.depuis.model.AppData
import app.depuis.model.DATA_VERSION
import kotlinx.serialization.SerializationException
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Sauvegarde chiffrée par mot de passe : PBKDF2-HMAC-SHA256 puis AES-256-GCM.
 * Format : en-tête (8 octets) | sel (16) | nonce (12) | données chiffrées et authentifiées.
 */
object Backup {
    const val MIN_PASSWORD = 8
    const val MAX_FILE_BYTES = 10 * 1024 * 1024

    enum class Failure { NOT_A_BACKUP, WRONG_PASSWORD, NEWER_VERSION }
    class BackupException(val failure: Failure) : Exception(failure.name)

    private val HEADER = "DEPUIS1\n".toByteArray(Charsets.US_ASCII)
    private const val SALT = 16
    private const val NONCE = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 600_000

    fun encrypt(data: AppData, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT).also(random::nextBytes)
        val nonce = ByteArray(NONCE).also(random::nextBytes)
        val sealed = cipher(Cipher.ENCRYPT_MODE, password, salt, nonce)
            .doFinal(json.encodeToString(data).toByteArray())
        return HEADER + salt + nonce + sealed
    }

    fun decrypt(bytes: ByteArray, password: String): AppData {
        val prefix = HEADER.size + SALT + NONCE
        if (bytes.size < prefix + TAG_BITS / 8 || !bytes.copyOf(HEADER.size).contentEquals(HEADER)) {
            throw BackupException(Failure.NOT_A_BACKUP)
        }
        val salt = bytes.copyOfRange(HEADER.size, HEADER.size + SALT)
        val nonce = bytes.copyOfRange(HEADER.size + SALT, prefix)
        val plain = try {
            cipher(Cipher.DECRYPT_MODE, password, salt, nonce).doFinal(bytes, prefix, bytes.size - prefix)
        } catch (e: GeneralSecurityException) {
            throw BackupException(Failure.WRONG_PASSWORD)
        }
        val data = try {
            json.decodeFromString<AppData>(plain.decodeToString())
        } catch (e: SerializationException) {
            throw BackupException(Failure.NOT_A_BACKUP)
        }
        if (data.version > DATA_VERSION) throw BackupException(Failure.NEWER_VERSION)
        return data
    }

    private fun cipher(mode: Int, password: String, salt: ByteArray, nonce: ByteArray): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(HEADER)
        }
    }
}
