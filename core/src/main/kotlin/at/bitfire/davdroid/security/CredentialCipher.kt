/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import at.bitfire.davdroid.BuildConfig
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import com.davx5.feature.backuptransfer.api.CredentialsKeyBackup
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Optional
import java.util.logging.Level
import java.util.logging.Logger
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * AES-256-GCM encryption for credentials.
 *
 * Envelope encryption is used:
 *
 * - Data is encrypted with a random 256-bit *data key*.
 * - The data key is stored locally, wrapped (encrypted) with a non-extractable *wrapping key* from the Android Keystore.
 *   The wrapping key never leaves the Keystore (and doesn't survive a device transfer).
 * - If a [CredentialsKeyBackup] is provided (optional, for instance by the Google Play variant), the data key is also stored
 *   there. It's restored from there when there's no usable local data key (new or restored device), and re-wrapped
 *   with a new wrapping key. Without a [CredentialsKeyBackup] (for instance in OSE), the data key is never exported and the
 *   credentials are bound to the device.
 *
 * All methods are main-safe: they switch to the IO dispatcher themselves.
 */
@Singleton
class CredentialCipher @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    keyBackup: Optional<CredentialsKeyBackup>
) {

    /** optional external backup of the data key, so that credentials survive a device transfer */
    private val backup: CredentialsKeyBackup? = keyBackup.orElse(null)

    private val logger = Logger.getLogger(javaClass.name)
    private val prefs: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences(PREF_FILE_NAME, Context.MODE_PRIVATE)
    }

    /** Serializes access to [dataKey] and key creation / restoring, so that no two different keys are generated. */
    private val keyLock = Mutex()
    private var dataKey: SecretKey? = null


    /**
     * @param associatedData authenticated (but not encrypted) data that has to be the same when decrypting
     *
     * @return IV followed by ciphertext
     */
    suspend fun encryptBytes(plainBytes: ByteArray, associatedData: ByteArray? = null): ByteArray {
        val key = getDataKey()
        return withContext(ioDispatcher) {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, key)
                if (associatedData != null) updateAAD(associatedData)
            }
            cipher.iv + cipher.doFinal(plainBytes)      // IV is 12 bytes for GCM
        }
    }

    /**
     * @param payload IV followed by ciphertext (as returned by [encryptBytes])
     *
     * @throws GeneralSecurityException if tampered, wrong associated data, or unrecoverable on a restored device
     */
    suspend fun decryptBytes(payload: ByteArray, associatedData: ByteArray? = null): ByteArray {
        val key = getDataKey()
        return withContext(ioDispatcher) {
            decrypt(key, payload, associatedData)
        }
    }

    suspend fun encryptSecret(plainSecret: String, associatedData: ByteArray? = null): ByteArray =
        encryptBytes(plainSecret.toByteArray(StandardCharsets.UTF_8), associatedData)

    suspend fun decryptSecret(payload: ByteArray, associatedData: ByteArray? = null): String =
        String(decryptBytes(payload, associatedData), StandardCharsets.UTF_8)


    // data key management

    /**
     * Gets the data key. Uses the local one if possible, otherwise restores it from [backup], otherwise generates
     * a new one.
     */
    private suspend fun getDataKey(): SecretKey = keyLock.withLock {
        dataKey?.let { return@withLock it }

        val key = withContext(ioDispatcher) { loadOrRestoreOrCreateDataKey() }
        dataKey = key
        key
    }

    /** Blocking Keystore / preferences access, so only call from [ioDispatcher]. */
    private suspend fun loadOrRestoreOrCreateDataKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

        // 1. local data key
        prefs.getString(PREF_WRAPPED_KEY, null)?.let { wrapped ->
            if (!keyStore.containsAlias(WRAPPING_KEY_ALIAS)) {
                // can't be unwrapped anymore (for instance after a device restore), so discard it
                logger.warning("Credentials key exists, but its wrapping key is lost. Discarding it.")
                discardLocalDataKey()
            } else
                try {
                    val key = unwrap(Base64.decode(wrapped, Base64.NO_WRAP))
                    if (backup != null && !prefs.getBoolean(PREF_BACKED_UP, false))
                        backUpDataKey(key, backup)
                    return key
                } catch (e: GeneralSecurityException) {
                    logger.log(Level.WARNING, "Couldn't unwrap credentials key. Discarding it.", e)
                    discardLocalDataKey()
                }
        }

        // 2. data key from backup
        if (backup != null) {
            // If the backup can't be read, this throws: continuing would generate a new key and replace the good one
            // in the backup, which would make transferred credentials permanently unreadable. As the key is
            // not cached, it's attempted again on the next call.
            val bytes = withTimeout(BACKUP_TIMEOUT) { backup.retrieve() }
            if (bytes != null) {
                try {
                    val key = parseBackup(bytes)
                    saveLocally(key)
                    prefs.edit { putBoolean(PREF_BACKED_UP, true) }
                    logger.info("Restored credentials key from backup")
                    return key
                } finally {
                    bytes.fill(0)
                }
            }
        }

        // 3. new data key
        val key = SecretKeySpec(ByteArray(KEY_SIZE_BYTES).also { SecureRandom().nextBytes(it) }, KeyProperties.KEY_ALGORITHM_AES)
        saveLocally(key)
        if (backup != null)
            backUpDataKey(key, backup)
        return key
    }

    private fun discardLocalDataKey() {
        prefs.edit {
            remove(PREF_WRAPPED_KEY)
            remove(PREF_BACKED_UP)
        }
    }

    /** Wraps [key] with the (possibly newly generated) wrapping key and persists it. */
    private fun saveLocally(key: SecretKey) {
        val wrapped = Base64.encodeToString(wrap(key), Base64.NO_WRAP)
        if (!prefs.edit().putString(PREF_WRAPPED_KEY, wrapped).commit())
            throw GeneralSecurityException("Couldn't persist credentials key")
    }

    /** Stores the data key in [backup]; if that fails, it's retried the next time the key is loaded. */
    private suspend fun backUpDataKey(key: SecretKey, backup: CredentialsKeyBackup) {
        val bytes = byteArrayOf(BACKUP_FORMAT_VERSION) + key.encoded
        try {
            withTimeout(BACKUP_TIMEOUT) { backup.store(bytes) }
            prefs.edit { putBoolean(PREF_BACKED_UP, true) }
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Couldn't back up credentials key", e)
        } finally {
            bytes.fill(0)
        }
    }

    private fun parseBackup(bytes: ByteArray): SecretKey {
        if (bytes.size != 1 + KEY_SIZE_BYTES || bytes[0] != BACKUP_FORMAT_VERSION)
            throw GeneralSecurityException("Unsupported credentials key backup format")
        return SecretKeySpec(bytes.copyOfRange(1, bytes.size), KeyProperties.KEY_ALGORITHM_AES)
    }

    private fun wrap(key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateWrappingKey())
            updateAAD(WRAP_AAD)
        }
        return cipher.iv + cipher.doFinal(key.encoded)
    }

    private fun unwrap(wrapped: ByteArray): SecretKey {
        val keyBytes = decrypt(getOrCreateWrappingKey(), wrapped, WRAP_AAD)
        try {
            return SecretKeySpec(keyBytes, KeyProperties.KEY_ALGORITHM_AES)
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun getOrCreateWrappingKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(WRAPPING_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let {
            return it
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        keyGenerator.init(
            KeyGenParameterSpec.Builder(WRAPPING_KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BYTES * 8)
                .build()
        )
        return keyGenerator.generateKey()
    }

    private fun decrypt(key: SecretKey, payload: ByteArray, associatedData: ByteArray?): ByteArray {
        require(payload.size > GCM_IV_LENGTH_BYTES) { "Invalid encrypted payload size" }
        val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)

        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            if (associatedData != null) updateAAD(associatedData)
        }
        return cipher.doFinal(ciphertext)
    }


    companion object {
        internal const val ANDROID_KEYSTORE = "AndroidKeyStore"
        internal const val TRANSFORMATION = "AES/GCM/NoPadding"
        internal const val GCM_IV_LENGTH_BYTES = 12
        internal const val GCM_TAG_LENGTH_BITS = 128
        internal const val KEY_SIZE_BYTES = 32

        /** version of the format of the data key in [CredentialsKeyBackup] (version byte + raw key) */
        internal const val BACKUP_FORMAT_VERSION: Byte = 1

        internal const val PREF_FILE_NAME = "credential_key_prefs"
        internal const val PREF_WRAPPED_KEY = "wrapped_key"
        internal const val PREF_BACKED_UP = "key_backed_up"

        private val VARIANT_PREFIX = BuildConfig.LIBRARY_PACKAGE_NAME.substringAfterLast('.')
        internal val WRAPPING_KEY_ALIAS = "${VARIANT_PREFIX}_credentials_wrapping_key"

        private val WRAP_AAD = "credentials.dataKey".toByteArray(StandardCharsets.UTF_8)
        private val BACKUP_TIMEOUT = 10.seconds
    }

}
