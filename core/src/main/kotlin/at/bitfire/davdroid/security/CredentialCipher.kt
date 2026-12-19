/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AES-256-GCM encryption with a non-extractable key from the Android Keystore.
 *
 * All methods are main-safe: they switch to the IO dispatcher themselves.
 */
@Singleton
class CredentialCipher @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    /** Two concurrent calls to [getOrCreateSecretKey] could generate two different keys, so they're serialized. */
    private val keyCreationLock = Mutex()

    /**
     * @param associatedData authenticated (but not encrypted) data that has to be the same when decrypting
     *
     * @return IV followed by ciphertext
     */
    suspend fun encryptBytes(plainBytes: ByteArray, associatedData: ByteArray? = null): ByteArray = withContext(ioDispatcher) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            if (associatedData != null) updateAAD(associatedData)
        }
        val iv = cipher.iv // 12 bytes for GCM
        val encrypted = cipher.doFinal(plainBytes)
        ByteArray(iv.size + encrypted.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(encrypted, 0, this, iv.size, encrypted.size)
        }
    }

    /**
     * @param payload IV followed by ciphertext (as returned by [encryptBytes])
     */
    suspend fun decryptBytes(payload: ByteArray, associatedData: ByteArray? = null): ByteArray = withContext(ioDispatcher) {
        if (payload.size <= GCM_IV_LENGTH_BYTES)
            throw CredentialDecryptionException("Invalid encrypted payload size")

        // never create a key when decrypting: a new key could never decrypt existing data
        val key = try {
            getSecretKey() ?: throw CannotDecryptWithoutSecretKeyException("Encryption key not found (lost after restore?)")
        } catch (e: GeneralSecurityException) {
            throw CannotDecryptWithoutSecretKeyException("Couldn't fetch encryption key from Keystore", e)
        }
        try {
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)

            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                if (associatedData != null) updateAAD(associatedData)
            }
            cipher.doFinal(ciphertext)
        } catch (e: GeneralSecurityException) {
            // wrong key, wrong associated data, tampered/corrupt data, invalidated key, ...
            throw CredentialDecryptionException("Couldn't decrypt data", e)
        }
    }

    suspend fun encryptSecret(plainSecret: String, associatedData: ByteArray? = null): ByteArray =
        encryptBytes(plainSecret.toByteArray(StandardCharsets.UTF_8), associatedData)

    suspend fun decryptSecret(payload: ByteArray, associatedData: ByteArray? = null): String =
        String(decryptBytes(payload, associatedData), StandardCharsets.UTF_8)

    private suspend fun getSecretKey(): SecretKey? = withContext(ioDispatcher) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
    }

    /** Blocking Keystore access, so only call from [ioDispatcher]. */
    private suspend fun getOrCreateSecretKey(): SecretKey = keyCreationLock.withLock {
        val existing = getSecretKey()
        if (existing != null)
            return@withLock existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()

        keyGenerator.init(spec)
        keyGenerator.generateKey()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_ALIAS = "davx5_credentials_aes_gcm"
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}

/**
 * Stored data can't be decrypted, for instance because the Keystore key is lost (device restore) or the data is corrupt.
 */
open class CredentialDecryptionException(message: String, cause: Throwable? = null) : Exception(message, cause)

class CannotDecryptWithoutSecretKeyException(
    message: String,
    cause: Throwable? = null
) : CredentialDecryptionException(message, cause)
