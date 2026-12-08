/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import net.openid.appauth.AuthState

fun EncryptedCredentials.decrypt(cipher: CredentialCipher): Credentials {
    val decryptedPassword = password?.let(cipher::decryptSecret)
        ?.toSensitiveString()
    val decryptedAuthState = authState?.let(cipher::decryptSecret)
        ?.let { AuthState.jsonDeserialize(it) }

    return Credentials(username, decryptedPassword, certificateAlias, decryptedAuthState)
}

fun Credentials.encrypt(cipher: CredentialCipher): EncryptedCredentials {
    val encryptedPassword = password
        ?.asString()
        ?.let(cipher::encryptSecret)
    val encryptedAuthState = authState
        ?.jsonSerializeString()
        ?.let(cipher::encryptSecret)

    return EncryptedCredentials(username, encryptedPassword, certificateAlias, encryptedAuthState)
}
