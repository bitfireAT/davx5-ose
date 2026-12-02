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
        val decryptedPassword = password?.let { cipher.decryptSecret(it, CONTEXT_PASSWORD) }
            ?.toSensitiveString()
        val decryptedAuthState = authState?.let { cipher.decryptSecret(it, CONTEXT_AUTH_STATE) }
            ?.let { AuthState.jsonDeserialize(it) }

        return Credentials(username, decryptedPassword, certificateAlias, decryptedAuthState)
    }

    companion object {
        /** Associated data contexts, so that the password and auth state ciphertexts can't be swapped. */
        private const val CONTEXT_PASSWORD = "password"
        private const val CONTEXT_AUTH_STATE = "authState"

        fun fromCredentials(credentials: Credentials, cipher: CredentialCipher): EncryptedCredentials {
            val encryptedPassword = credentials.password
                ?.asString()
                ?.let { cipher.encryptSecret(it, CONTEXT_PASSWORD) }
            val encryptedAuthState = credentials.authState
                ?.jsonSerializeString()
                ?.let { cipher.encryptSecret(it, CONTEXT_AUTH_STATE) }

            return with(credentials) {
                EncryptedCredentials(username, encryptedPassword, certificateAlias, encryptedAuthState)
            }
        }
    }
}
