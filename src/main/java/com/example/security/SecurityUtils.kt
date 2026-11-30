package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.first
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private val Context.securityDataStore by preferencesDataStore(name = "gatherdesk_secure_prefs")

object SecurityUtils {
    private const val KEYSTORE_ALIAS = "gatherdesk_hmac_wrap_key"
    private val HMAC_SECRET_KEY = stringPreferencesKey("wrapped_hmac_secret")
    private val DEVICE_ID_KEY = stringPreferencesKey("local_device_uuid")
    private val EXPECTED_FEE_PAISA_KEY = longPreferencesKey("expected_fee_paisa")

    private val secureRandom = SecureRandom()

    @Volatile private var cachedDeviceId: String? = null
    @Volatile private var cachedHmacKey: ByteArray? = null
    @Volatile private var cachedExpectedFeePaisa: Long? = null

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun currentAppVersion(): String = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("1.0")

    fun ensureUuidString(raw: String): String {
        return try {
            UUID.fromString(raw).toString()
        } catch (_: Exception) {
            UUID.nameUUIDFromBytes(raw.toByteArray(StandardCharsets.UTF_8)).toString()
        }
    }

    internal fun clearTestCaches() {
        cachedDeviceId = null
        cachedHmacKey = null
        cachedExpectedFeePaisa = null
    }

    suspend fun getOrCreateDeviceId(context: Context): String {
        cachedDeviceId?.let { return it }
        val prefs = context.securityDataStore.data.first()
        val existing = prefs[DEVICE_ID_KEY]
        if (!existing.isNullOrBlank()) {
            cachedDeviceId = existing
            return existing
        }
        val generated = UUID.randomUUID().toString()
        context.securityDataStore.edit { it[DEVICE_ID_KEY] = generated }
        cachedDeviceId = generated
        return generated
    }

    suspend fun getExpectedFeePaisa(context: Context): Long {
        cachedExpectedFeePaisa?.let { return it }
        val loaded = context.securityDataStore.data.first()[EXPECTED_FEE_PAISA_KEY] ?: 0L
        val clean = loaded.coerceAtLeast(0L)
        cachedExpectedFeePaisa = clean
        return clean
    }

    suspend fun setExpectedFeePaisa(context: Context, feePaisa: Long) {
        val clean = feePaisa.coerceAtLeast(0L)
        cachedExpectedFeePaisa = clean
        context.securityDataStore.edit { it[EXPECTED_FEE_PAISA_KEY] = clean }
    }

    suspend fun getOrCreateHmacKey(context: Context): ByteArray {
        cachedHmacKey?.let { return it }
        val prefs = context.securityDataStore.data.first()
        val wrapped = prefs[HMAC_SECRET_KEY]
        if (!wrapped.isNullOrBlank()) {
            decryptWithKeystoreOrFallback(wrapped)?.let {
                cachedHmacKey = it
                return it
            }
        }
        val rawSecret = ByteArray(32).also { secureRandom.nextBytes(it) }
        val encoded = encryptWithKeystoreOrFallback(rawSecret)
        context.securityDataStore.edit { it[HMAC_SECRET_KEY] = encoded }
        cachedHmacKey = rawSecret
        return rawSecret
    }

    fun generateOpaqueQrToken(passId: String, studentId: String, eventHash: String, hmacSecret: ByteArray): String {
        val nonce = ByteArray(6).also { secureRandom.nextBytes(it) }
            .joinToString("") { "%02X".format(it) }
        val payload = "$passId|$studentId|$eventHash|$nonce"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(hmacSecret, "HmacSHA256"))
        val sig = mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8))
            .take(12).joinToString("") { "%02X".format(it) }
        return "GD.$nonce.$sig"
    }

    fun generatePassCode(sequenceHint: Int): String {
        val rand = ByteArray(2).also { secureRandom.nextBytes(it) }
            .joinToString("") { "%02X".format(it) }
        return "GD-${sequenceHint.toString().padStart(4, '0')}-$rand"
    }

    private fun getOrCreateAesKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey) ?: run {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                generator.init(
                    KeyGenParameterSpec.Builder(
                        KEYSTORE_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                generator.generateKey()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun encryptWithKeystoreOrFallback(plain: ByteArray): String {
        val key = getOrCreateAesKey()
        if (key != null) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plain)
            return "KS:" + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        }
        return "RAW:" + Base64.encodeToString(plain, Base64.NO_WRAP)
    }

    private fun decryptWithKeystoreOrFallback(encoded: String): ByteArray? {
        return try {
            if (encoded.startsWith("KS:")) {
                val parts = encoded.removePrefix("KS:").split(":")
                if (parts.size != 2) return null
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
                val key = getOrCreateAesKey() ?: return null
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                cipher.doFinal(cipherBytes)
            } else if (encoded.startsWith("RAW:")) {
                Base64.decode(encoded.removePrefix("RAW:"), Base64.NO_WRAP)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
