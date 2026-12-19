/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import net.openid.appauth.AuthState
import org.json.JSONException
import java.nio.charset.StandardCharsets
import javax.inject.Inject

/**
 * Converts between [Credentials] and [EncryptedCredentials] using [CredentialCipher].
 *
 * The associated data binds a ciphertext to its field and to its WebDAV mount, so that encrypted values can't be
 * swapped between fields or between mounts (decryption then fails the GCM authentication).
 */
class CredentialsMapper @Inject constructor(
    private val cipher: CredentialCipher
) {

    /**
     * @throws CredentialDecryptionException if the credentials can't be decrypted or parsed
     */
    suspend fun decrypt(encrypted: EncryptedCredentials, mountId: Long): Credentials {
        val password = encrypted.password
            ?.let { cipher.decryptSecret(it, passwordAad(mountId)) }
            ?.toSensitiveString()
        val authState = encrypted.authState
            ?.let { cipher.decryptSecret(it, authStateAad(mountId)) }
            ?.let {
                try {
                    AuthState.jsonDeserialize(it)
                } catch (e: JSONException) {
                    throw CredentialDecryptionException("Couldn't parse decrypted auth state", e)
                }
            }

        return Credentials(encrypted.username, password, encrypted.certificateAlias, authState)
    }

    suspend fun encrypt(credentials: Credentials, mountId: Long): EncryptedCredentials {
        val password = credentials.password
            ?.asString()
            ?.let { cipher.encryptSecret(it, passwordAad(mountId)) }
        val authState = credentials.authState
            ?.jsonSerializeString()
            ?.let { cipher.encryptSecret(it, authStateAad(mountId)) }

        return EncryptedCredentials(credentials.username, password, credentials.certificateAlias, authState)
    }

    private fun passwordAad(mountId: Long) = "credentials.password:$mountId".toByteArray(StandardCharsets.UTF_8)
    private fun authStateAad(mountId: Long) = "credentials.authState:$mountId".toByteArray(StandardCharsets.UTF_8)

}
