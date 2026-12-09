/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.annotation.WorkerThread
import at.bitfire.davdroid.BuildConfig
import at.bitfire.davdroid.security.CredentialCipher.getOrCreateSecretKey
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.concurrent.locks.ReentrantLock
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.concurrent.withLock

object CredentialCipher {

    private val keyAlias: String by lazy {
        val suffix = BuildConfig.LIBRARY_PACKAGE_NAME.substringAfterLast('.')
        "${suffix}_credentials_aes_gcm"
    }

    @WorkerThread
    fun encryptBytes(plainBytes: ByteArray, associatedData: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            if (associatedData != null) updateAAD(associatedData)
        }
        val iv = cipher.iv // 12 bytes for GCM
        val encrypted = cipher.doFinal(plainBytes)
        return ByteArray(iv.size + encrypted.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(encrypted, 0, this, iv.size, encrypted.size)
        }
    }

    @WorkerThread
    fun decryptBytes(payload: ByteArray, associatedData: ByteArray? = null): ByteArray {
        require(payload.size > GCM_IV_LENGTH_BYTES) { "Invalid encrypted payload size" }
        val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)

        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            if (associatedData != null) updateAAD(associatedData)
        }
        return cipher.doFinal(ciphertext)
    }

    @WorkerThread
    fun encryptSecret(plainSecret: String, associatedData: ByteArray? = null): ByteArray =
        encryptBytes(plainSecret.toByteArray(StandardCharsets.UTF_8), associatedData)

    @WorkerThread
    fun decryptSecret(payload: ByteArray, associatedData: ByteArray? = null): String =
        String(decryptBytes(payload, associatedData), StandardCharsets.UTF_8)

    /**
     * Two concurrent calls to [getOrCreateSecretKey] can generate two different keys. This lock makes sure one call
     * goes after the other.
     */
    private val keyCreationLock = ReentrantLock()

    private fun getOrCreateSecretKey(): SecretKey = keyCreationLock.withLock {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null)
            return@withLock existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()

        keyGenerator.init(spec)
        keyGenerator.generateKey()
    }

    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val GCM_IV_LENGTH_BYTES = 12
    const val GCM_TAG_LENGTH_BITS = 128
}
