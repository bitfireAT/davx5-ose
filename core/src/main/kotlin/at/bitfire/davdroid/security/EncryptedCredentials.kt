/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import at.bitfire.davdroid.settings.Credentials
import at.bitfire.davdroid.util.Base64ByteArraySerializer
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import kotlinx.serialization.Serializable
import net.openid.appauth.AuthState

@Serializable
class EncryptedCredentials(
    val username: String? = null,
    @Serializable(Base64ByteArraySerializer::class)
    val password: ByteArray? = null,
    val certificateAlias: String? = null,
    @Serializable(Base64ByteArraySerializer::class)
    val authState: ByteArray? = null
) {
    fun decrypt(cipher: CredentialCipher): Credentials {
        val decryptedPassword = password?.let(cipher::decryptSecret)
            ?.toSensitiveString()
        val decryptedAuthState = authState?.let(cipher::decryptSecret)
            ?.let { AuthState.jsonDeserialize(it) }

        return Credentials(username, decryptedPassword, certificateAlias, decryptedAuthState)
    }

    companion object {
        fun fromCredentials(credentials: Credentials, cipher: CredentialCipher): EncryptedCredentials {
            val encryptedPassword = credentials.password
                ?.asString()
                ?.let(cipher::encryptSecret)
            val encryptedAuthState = credentials.authState
                ?.jsonSerializeString()
                ?.let(cipher::encryptSecret)

            return with(credentials) {
                EncryptedCredentials(username, encryptedPassword, certificateAlias, encryptedAuthState)
            }
        }
    }
}
