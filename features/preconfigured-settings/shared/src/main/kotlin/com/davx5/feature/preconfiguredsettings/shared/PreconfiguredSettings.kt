/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared

import at.bitfire.davdroid.settings.Credentials
import at.bitfire.davdroid.ui.setup.LoginInfo
import at.bitfire.davdroid.util.DavUtils.toURIorNull
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import kotlinx.serialization.Serializable

/**
 * Represents preconfigured settings for establishing a connection to a CalDAV/CardDAV server.
 *
 * This class holds the necessary configuration details such as the base root
 * URI and basic authentication credentials.
 */
@Serializable
data class PreconfiguredSettings(
    val baseRoot: String? = null,
    val basicAuth: BasicAuthCredentials? = null,
) {
    /**
     * Obtains an instance of [LoginInfo] from the data of the preconfigured settings.
     * @throws IllegalStateException if [baseRoot] is `null` or invalid.
     */
    fun toLoginInfo(
        preconfigurationUrl: String,
        overrideCredentials: BasicAuthCredentials?
    ): LoginInfo {
        checkNotNull(baseRoot) { "baseRoot cannot be null." }
        val baseRootURI = baseRoot.toURIorNull()
        checkNotNull(baseRootURI) { "baseRoot is not a valid URI." }

        val basicAuth = basicAuth?.overrideWith(overrideCredentials)

        return LoginInfo(
            baseUri = baseRootURI,
            credentials = basicAuth?.toCredentials(),
            suggestedAccountName = basicAuth?.username,
            preconfigurationUrl = preconfigurationUrl
        )
    }

    fun actionRequired(overrideCredentials: BasicAuthCredentials?): Boolean {
        return basicAuth != null && (basicAuth.shouldAskForUsername(overrideCredentials) || basicAuth.shouldAskForPassword(overrideCredentials))
    }

    @Serializable
    data class BasicAuthCredentials(
        val usernameRequired: Boolean = true,
        val username: String? = null,
        val passwordRequired: Boolean = true,
        val password: String? = null
    ) {
        /**
         * Whether the user has to be asked for the username: it's required, the preconfigured settings
         * don't provide it, and the user hasn't entered one yet in [overrideCredentials].
         */
        fun shouldAskForUsername(overrideCredentials: BasicAuthCredentials?): Boolean =
            usernameRequired && username.isNullOrEmpty() && overrideCredentials?.username.isNullOrBlank()

        /**
         * Whether the user has to be asked for the password: it's required, the preconfigured settings
         * don't provide it, and the user hasn't entered one yet in [overrideCredentials].
         */
        fun shouldAskForPassword(overrideCredentials: BasicAuthCredentials?): Boolean =
            passwordRequired && password.isNullOrEmpty() && overrideCredentials?.password.isNullOrBlank()

        /**
         * Returns a copy with the username and password replaced by those of [other], if they are not null or blank.
         * Blank values mean "not entered", so they don't replace what the preconfigured settings provide.
         */
        fun overrideWith(other: BasicAuthCredentials? = null): BasicAuthCredentials = copy(
            username = other?.username?.takeUnless { it.isBlank() } ?: username,
            password = other?.password?.takeUnless { it.isBlank() } ?: password
        )

        fun toCredentials(): Credentials = Credentials(username, password?.toSensitiveString())

        override fun toString(): String {
            return "BasicAuthCredentials[usernameRequired=$usernameRequired, username=$username, passwordRequired=$passwordRequired, password=${password?.let { "***" } ?: "null"}]"
        }
    }
}
