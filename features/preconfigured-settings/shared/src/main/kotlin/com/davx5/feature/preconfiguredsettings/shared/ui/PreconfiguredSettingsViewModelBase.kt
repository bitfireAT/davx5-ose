/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import at.bitfire.davdroid.ui.setup.LoginInfo
import com.davx5.feature.preconfiguredsettings.shared.InvalidPreconfiguredSettingsException
import io.ktor.http.parseUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

abstract class PreconfiguredSettingsViewModelBase : ViewModel() {

    val uiState: StateFlow<PreconfigurationUiState>
        field = MutableStateFlow(PreconfigurationUiState())

    protected fun updateUiState(transform: (PreconfigurationUiState) -> PreconfigurationUiState) {
        uiState.update(transform)
    }

    protected fun setError(exception: Exception) {
        updateUiState { it.copy(error = exception) }
    }

    fun dismissError() {
        updateUiState { it.copy(error = null) }
    }

    fun updateUrl(url: String) {
        updateUiState { it.copy(url = url) }
    }

    fun setUsername(username: String?) {
        updateUiState { it.copy(overrideUsername = username) }
    }

    fun setPassword(password: String?) {
        updateUiState { it.copy(overridePassword = password) }
    }

    private var intentHandled = false

    /**
     * Marks the config URL from the launching intent as handled, so that it's only fetched
     * automatically once per view model (and not again after navigating back to the login page).
     *
     * @return `true` if this is the first call (the intent has to be handled now), `false` if it was already handled
     */
    fun markIntentHandled(): Boolean {
        if (intentHandled) return false
        intentHandled = true
        return true
    }

    /**
     * Extract config URL from intent (camera, QR code scanner or other apps)
     *
     * Example: `davx5://setup?config=https://example.com/config.json`
     */
    fun extractConfigUrl(uri: Uri): String? {
        return if (uri.scheme == "davx5") {
            uri.getQueryParameter("config")?.takeIf { it.isNotEmpty() && parseUrl(it) != null }
        } else {
            null
        }
    }

    /**
     * Tries to fetch the preconfigured settings from [url], and calls [onLogin] if some valid [LoginInfo] was provided.
     *
     * Potentially occurring exceptions are sent to [uiState]. Especially interesting could be:
     *
     * - [InvalidPreconfiguredSettingsException] – If the server responded with an error, or the response given is not valid.
     * - [IllegalStateException] – If the base root given by the server is missing or invalid.
     * - [javax.net.ssl.SSLHandshakeException] – On TLS problems, for instance if the certificate is unknown/invalid
     */
    abstract fun fetchPreconfiguredSettings(url: String, onLogin: (LoginInfo) -> Unit)

}
