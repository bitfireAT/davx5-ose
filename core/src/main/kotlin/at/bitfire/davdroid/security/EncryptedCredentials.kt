/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import at.bitfire.davdroid.util.Base64ByteArraySerializer
import kotlinx.serialization.Serializable

@Serializable
data class EncryptedCredentials(
    val username: String? = null,
    @Serializable(Base64ByteArraySerializer::class)
    val password: ByteArray? = null,
    val certificateAlias: String? = null,
    @Serializable(Base64ByteArraySerializer::class)
    val authState: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as EncryptedCredentials

        if (username != other.username) return false
        if (!password.contentEquals(other.password)) return false
        if (certificateAlias != other.certificateAlias) return false
        if (!authState.contentEquals(other.authState)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = username.hashCode()
        result = 31 * result + (password?.contentHashCode() ?: 0)
        result = 31 * result + certificateAlias.hashCode()
        result = 31 * result + (authState?.contentHashCode() ?: 0)
        return result
    }
}
