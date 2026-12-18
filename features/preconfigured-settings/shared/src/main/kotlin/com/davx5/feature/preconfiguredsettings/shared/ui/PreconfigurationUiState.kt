/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared.ui

import com.davx5.feature.preconfiguredsettings.shared.PreconfiguredSettings

data class PreconfigurationUiState(
    val askingForUsername: Boolean = false,
    val overrideUsername: String? = null,
    val askingForPassword: Boolean = false,
    val overridePassword: String? = null,

    val error: Exception? = null
) {
    fun overrideCredentials() = PreconfiguredSettings.BasicAuthCredentials(
        username = overrideUsername,
        password = overridePassword
    ).takeIf { overrideUsername != null || overridePassword != null }
}
