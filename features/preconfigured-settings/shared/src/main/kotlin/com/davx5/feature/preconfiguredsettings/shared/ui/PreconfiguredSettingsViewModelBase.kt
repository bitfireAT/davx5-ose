/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.ui.setup.LoginInfo
import com.davx5.feature.preconfiguredsettings.shared.InvalidPreconfiguredSettingsException
import com.davx5.feature.preconfiguredsettings.shared.PreconfigurationRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.logging.Level
import java.util.logging.Logger

abstract class PreconfiguredSettingsViewModelBase(
    private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger,
    private val preconfigurationRepository: PreconfigurationRepository
) : ViewModel() {

    val uiState: StateFlow<PreconfigurationUiState>
        field = MutableStateFlow(PreconfigurationUiState())

    private var intentHandled = false

    /** Configuration URL the current overrides and prompt flags in [uiState] belong to. */
    private var currentUrl: String? = null
    private var fetchJob: Job? = null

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

    protected fun setError(exception: Exception) {
        uiState.update { it.copy(error = exception) }
    }

    fun dismissError() {
        uiState.update { it.copy(error = null) }
    }

    fun setUsername(username: String?) {
        uiState.update { it.copy(overrideUsername = username) }
    }

    fun setPassword(password: String?) {
        uiState.update { it.copy(overridePassword = password) }
    }

    /**
     * Tries to fetch the preconfigured settings from [url], and calls [onLogin] if some valid [LoginInfo] was provided.
     *
     * Potentially occurring exceptions are sent to [error]. Especially interesting could be:
     *
     * - [InvalidPreconfiguredSettingsException] – If the server responded with an error, or the response given is not valid.
     * - [IllegalStateException] – If the base root given by the server is missing or invalid.
     * - [javax.net.ssl.SSLHandshakeException] – On TLS problems, for instance if the certificate is unknown/invalid
     */
    fun fetchPreconfiguredSettings(url: String, onLogin: (LoginInfo) -> Unit) {
        // Credentials entered for one configuration must never be sent to another one.
        // A pending fetch for a previous URL is cancelled so that its result can't be applied.
        if (url != currentUrl) {
            fetchJob?.cancel()
            currentUrl = url
            uiState.update {
                it.copy(
                    askingForUsername = false,
                    overrideUsername = null,
                    askingForPassword = false,
                    overridePassword = null
                )
            }
        }

        fetchJob = viewModelScope.launch(ioDispatcher) {
            val preconfiguredSettings = try {
                preconfigurationRepository.fetchPreconfiguredSettings(url)
            } catch (e: Exception) {
                logger.log(Level.WARNING, "Couldn't fetch preconfigured settings", e)
                uiState.update { it.copy(error = e) }
                return@launch
            }

            val overrideCredentials = uiState.value.overrideCredentials()
            if (preconfiguredSettings.actionRequired(overrideCredentials)) {
                uiState.update {
                    it.copy(
                        askingForUsername = preconfiguredSettings.basicAuth?.shouldAskForUsername(overrideCredentials) == true,
                        askingForPassword = preconfiguredSettings.basicAuth?.shouldAskForPassword(overrideCredentials) == true
                    )
                }
                return@launch
            }

            // Provide the LoginInfo
            val loginInfo = try {
                preconfiguredSettings.toLoginInfo(url, overrideCredentials)
            } catch (e: IllegalStateException) {
                logger.log(Level.WARNING, "Invalid preconfigured settings", e)
                uiState.update { it.copy(error = e) }
                return@launch
            }
            onLogin(loginInfo)
        }
    }

}
