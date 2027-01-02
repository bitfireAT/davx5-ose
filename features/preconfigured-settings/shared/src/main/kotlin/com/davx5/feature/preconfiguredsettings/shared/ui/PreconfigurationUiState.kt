/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared.ui

import com.davx5.feature.preconfiguredsettings.shared.PreconfiguredSettings

data class PreconfigurationUiState(
    val url: String = "",
    val askingForUsername: Boolean = false,
    val overrideUsername: String? = null,
    val askingForPassword: Boolean = false,
    val overridePassword: String? = null,

    val error: Exception? = null
) {
    /**
     * Credentials entered by the user. Fields that are being asked for but left untouched
     * count as empty, since empty values are valid (RFC 7617 §2).
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc7617#section-2">RFC 7617 §2</a>
     */
    fun overrideCredentials() = PreconfiguredSettings.BasicAuthCredentials(
        username = overrideUsername ?: "".takeIf { askingForUsername },
        password = overridePassword ?: "".takeIf { askingForPassword }
    ).takeIf { it.username != null || it.password != null }
}
