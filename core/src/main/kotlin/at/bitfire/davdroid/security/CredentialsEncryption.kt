/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import androidx.annotation.WorkerThread
import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import net.openid.appauth.AuthState
import java.nio.charset.StandardCharsets

private val PASSWORD_AAD = "credentials.password".toByteArray(StandardCharsets.UTF_8)
private val AUTH_STATE_AAD = "credentials.authState".toByteArray(StandardCharsets.UTF_8)

@WorkerThread
fun EncryptedCredentials.decrypt(): Credentials {
    val decryptedPassword = password
        ?.let { CredentialCipher.decryptSecret(it, PASSWORD_AAD) }
        ?.toSensitiveString()
    val decryptedAuthState = authState
        ?.let { CredentialCipher.decryptSecret(it, AUTH_STATE_AAD) }
        ?.let { AuthState.jsonDeserialize(it) }

    return Credentials(username, decryptedPassword, certificateAlias, decryptedAuthState)
}

@WorkerThread
fun Credentials.encrypt(): EncryptedCredentials {
    val encryptedPassword = password
        ?.asString()
        ?.let { CredentialCipher.encryptSecret(it, PASSWORD_AAD) }
    val encryptedAuthState = authState
        ?.jsonSerializeString()
        ?.let { CredentialCipher.encryptSecret(it, AUTH_STATE_AAD) }

    return EncryptedCredentials(username, encryptedPassword, certificateAlias, encryptedAuthState)
}
