/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import androidx.annotation.WorkerThread
import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import net.openid.appauth.AuthState
import java.nio.charset.StandardCharsets

/**
 * The associated data binds a ciphertext to its field and to its WebDAV mount, so that encrypted values can't be
 * swapped between fields or between mounts (decryption then fails the GCM authentication).
 */
private fun passwordAad(mountId: Long) = "credentials.password:$mountId".toByteArray(StandardCharsets.UTF_8)
private fun authStateAad(mountId: Long) = "credentials.authState:$mountId".toByteArray(StandardCharsets.UTF_8)

@WorkerThread
fun EncryptedCredentials.decrypt(mountId: Long): Credentials {
    val decryptedPassword = password
        ?.let { CredentialCipher.decryptSecret(it, passwordAad(mountId)) }
        ?.toSensitiveString()
    val decryptedAuthState = authState
        ?.let { CredentialCipher.decryptSecret(it, authStateAad(mountId)) }
        ?.let { AuthState.jsonDeserialize(it) }

    return Credentials(username, decryptedPassword, certificateAlias, decryptedAuthState)
}

@WorkerThread
fun Credentials.encrypt(mountId: Long): EncryptedCredentials {
    val encryptedPassword = password
        ?.asString()
        ?.let { CredentialCipher.encryptSecret(it, passwordAad(mountId)) }
    val encryptedAuthState = authState
        ?.jsonSerializeString()
        ?.let { CredentialCipher.encryptSecret(it, authStateAad(mountId)) }

    return EncryptedCredentials(username, encryptedPassword, certificateAlias, encryptedAuthState)
}
