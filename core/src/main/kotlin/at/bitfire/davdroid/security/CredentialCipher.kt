/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import android.content.Context
import at.bitfire.davdroid.BuildConfig
import androidx.core.content.edit
import com.davx5.feature.backuptransfer.api.KeysetBackup
import com.google.crypto.tink.Aead
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.LegacyKeysetSerialization
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AesGcmKeyManager
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import com.google.crypto.tink.integration.android.AndroidKeystoreKmsClient
import com.google.crypto.tink.integration.android.SharedPrefKeysetWriter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@Singleton
class CredentialCipher(
    @ApplicationContext private val context: Context,
    /** optional external backup of the key set, so that credentials survive a device transfer */
    private val keysetBackup: KeysetBackup? = null
) {

    private val logger = Logger.getLogger(javaClass.name)
    private val prefs by lazy { context.applicationContext.getSharedPreferences(PREF_FILE_NAME, Context.MODE_PRIVATE) }

    private val aead: Aead by lazy {
        AeadConfig.register()

        if (keysetBackup != null)
            restoreKeysetIfNeeded(keysetBackup)

        val handle: KeysetHandle = AndroidKeysetManager.Builder()
            .withSharedPref(context.applicationContext, KEYSET_NAME, PREF_FILE_NAME)
            .withKeyTemplate(AesGcmKeyManager.aes256GcmTemplate())
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle

        if (keysetBackup != null && !prefs.getBoolean(PREF_KEYSET_BACKED_UP, false))
            backupKeyset(handle, keysetBackup)

        handle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    /**
     * On a new / restored device there's no usable local key set (the Keystore master key doesn't transfer), so the
     * key set is restored from [backup], if there's one.
     *
     * If the backup can't be read or applied, this throws: Continuing would generate a new key set and
     * (see [backupKeyset]) replace the good one in the backup, which would make transferred credentials permanently
     * unreadable. As the [aead] initialization is retried on the next call, it's attempted again later.
     */
    private fun restoreKeysetIfNeeded(backup: KeysetBackup) {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

        // A local key set whose master key is gone can't be used anymore, so discard it
        if (prefs.contains(KEYSET_NAME) && !keyStore.containsAlias(MASTER_KEY_ALIAS)) {
            logger.warning("Credentials key set exists, but its master key is lost. Discarding it.")
            prefs.edit {
                remove(KEYSET_NAME)
                remove(PREF_KEYSET_BACKED_UP)
            }
        }
        if (prefs.contains(KEYSET_NAME))
            return

        val bytes = runBlocking { withTimeout(BACKUP_TIMEOUT) { backup.retrieve() } }
            ?: return       // no backup → a new key set will be generated (and backed up)
        try {
            val handle = TinkProtoKeysetFormat.parseKeyset(bytes, InsecureSecretKeyAccess.get(), RegistryConfiguration.get())
            if (!keyStore.containsAlias(MASTER_KEY_ALIAS))
                AndroidKeystoreKmsClient.generateNewAeadKey(MASTER_KEY_URI)
            // same storage format that AndroidKeysetManager reads (empty associated data)
            LegacyKeysetSerialization.serializeEncryptedKeyset(
                handle,
                SharedPrefKeysetWriter(context.applicationContext, KEYSET_NAME, PREF_FILE_NAME),
                AndroidKeystoreKmsClient().getAead(MASTER_KEY_URI),
                ByteArray(0),
                RegistryConfiguration.get()
            )
            prefs.edit { putBoolean(PREF_KEYSET_BACKED_UP, true) }
            logger.info("Restored credentials key set from backup")
        } finally {
            bytes.fill(0)
        }
    }

    /** Stores the key set in [backup]; if that fails, it's retried the next time the cipher is created. */
    private fun backupKeyset(handle: KeysetHandle, backup: KeysetBackup) {
        try {
            val bytes = TinkProtoKeysetFormat.serializeKeyset(handle, InsecureSecretKeyAccess.get(), RegistryConfiguration.get())
            try {
                runBlocking { withTimeout(BACKUP_TIMEOUT) { backup.store(bytes) } }
                prefs.edit { putBoolean(PREF_KEYSET_BACKED_UP, true) }
            } finally {
                bytes.fill(0)
            }
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Couldn't back up credentials key set", e)
        }
    }

    /**
     * Encrypts a secret.
     *
     * @param plainSecret   the secret to encrypt
     * @param subject       identifies the kind of secret (for instance `"password"`); bound to the ciphertext as
     *                      associated data, so that ciphertexts of different kinds can't be swapped
     */
    fun encryptSecret(plainSecret: String, subject: String): ByteArray {
        val plaintextBytes = plainSecret.toByteArray(StandardCharsets.UTF_8)
        return try {
            aead.encrypt(plaintextBytes, associatedData(subject))
        } finally {
            plaintextBytes.fill(0)
        }
    }

    /**
     * @param subject   the same value that was used for [encryptSecret]
     *
     * @throws GeneralSecurityException if tampered, wrong context, or unrecoverable on a restored device
     */
    fun decryptSecret(ciphertext: ByteArray, subject: String): String {
        val decryptedBytes = aead.decrypt(ciphertext, associatedData(subject))
        return try {
            String(decryptedBytes, StandardCharsets.UTF_8)
        } finally {
            decryptedBytes.fill(0)
        }
    }

    private fun associatedData(subject: String): ByteArray =
        "credential.secret:$subject".toByteArray(StandardCharsets.UTF_8)

    companion object {
        private val VARIANT_PREFIX = BuildConfig.LIBRARY_PACKAGE_NAME.substringAfterLast('.')
        private val KEYSET_NAME = "${VARIANT_PREFIX}_credentials_keyset"
        private const val PREF_FILE_NAME = "tink_credential_prefs"
        private const val PREF_KEYSET_BACKED_UP = "keyset_backed_up"
        private val BACKUP_TIMEOUT = 10.seconds
        private val MASTER_KEY_ALIAS = "${VARIANT_PREFIX}_credentials_master_key"
        private val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
    }
}
