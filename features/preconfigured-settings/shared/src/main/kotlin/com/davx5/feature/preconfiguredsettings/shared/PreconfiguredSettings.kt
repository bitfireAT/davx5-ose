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

    /**
     * Basic auth settings. Its presence means that Basic auth is required; according to RFC 7617 §2
     * then both username and password must be set, but each of them may be empty.
     *
     * A `null` value means that the preconfigured settings don't provide it, so the user has to enter it.
     */
    @Serializable
    data class BasicAuthCredentials(
        val username: String? = null,
        val password: String? = null
    ) {
        /**
         * Whether the user has to be asked for the username: the preconfigured settings
         * don't provide it, and the user hasn't entered one yet in [overrideCredentials].
         * An empty username is valid.
         */
        fun shouldAskForUsername(overrideCredentials: BasicAuthCredentials?): Boolean =
            username == null && overrideCredentials?.username == null

        /**
         * Whether the user has to be asked for the password: the preconfigured settings
         * don't provide it, and the user hasn't entered one yet in [overrideCredentials].
         * An empty password is valid.
         */
        fun shouldAskForPassword(overrideCredentials: BasicAuthCredentials?): Boolean =
            password == null && overrideCredentials?.password == null

        /**
         * Returns a copy with the username and password replaced by those of [other], if they are not null.
         * Values provided by [other] are user input, so empty values are valid and replace the null ones.
         */
        fun overrideWith(other: BasicAuthCredentials? = null): BasicAuthCredentials = copy(
            username = other?.username ?: username,
            password = other?.password ?: password
        )

        /**
         * Credentials to use. Values that are still missing are sent empty (RFC 7617 §2).
         */
        fun toCredentials(): Credentials = Credentials(username.orEmpty(), password.orEmpty().toSensitiveString())

        override fun toString(): String {
            return "BasicAuthCredentials[username=${username ?: "null"}, password=${password?.let { "***" } ?: "null"}]"
        }
    }
}
