/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.externalscanner

import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.ui.setup.LoginInfo
import com.davx5.feature.preconfiguredsettings.shared.LocalizedException
import com.davx5.feature.preconfiguredsettings.shared.PreconfigurationRepository
import com.davx5.feature.preconfiguredsettings.shared.ui.PreconfiguredSettingsViewModelBase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.logging.Level
import java.util.logging.Logger
import com.davx5.feature.preconfiguredsettings.shared.R as sharedR

@HiltViewModel
class PreconfiguredSettingsViewModel @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger,
    private val preconfigurationRepository: PreconfigurationRepository
) : PreconfiguredSettingsViewModelBase() {

    /** Configuration URL the current overrides and prompt flags in [uiState] belong to. */
    private var currentUrl: String? = null
    private var fetchJob: Job? = null

    fun onScanQrCodeFailure() {
        setError(LocalizedException(R.string.preconfigured_settings_external_scanner_error_no_app_found))
    }

    /**
     * Handles the result of a QR code scan: extracts the config URL and fetches the settings from it.
     *
     * @param onConfigUrl  called with the extracted config URL before fetching, so that the caller can
     *                     keep it for retries (for instance after the user has entered missing credentials)
     */
    fun handleScanResult(scanResult: String, onConfigUrl: (String) -> Unit, onLogin: (LoginInfo) -> Unit) {
        val configUrl = extractConfigUrl(scanResult.toUri())
        if (configUrl == null) {
            setError(LocalizedException(sharedR.string.preconfigured_settings_error_no_config_url))
            return
        }

        onConfigUrl(configUrl)
        fetchPreconfiguredSettings(configUrl, onLogin)
    }

    override fun fetchPreconfiguredSettings(url: String, onLogin: (LoginInfo) -> Unit) {
        // Credentials entered for one configuration must never be sent to another one.
        // A pending fetch for a previous URL is cancelled so that its result can't be applied.
        if (url != currentUrl) {
            fetchJob?.cancel()
            currentUrl = url
            updateUiState {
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.log(Level.WARNING, "Couldn't fetch preconfigured settings", e)
                setError(e)
                return@launch
            }

            val overrideCredentials = uiState.value.overrideCredentials()
            if (preconfiguredSettings.actionRequired(overrideCredentials)) {
                updateUiState {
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
                setError(e)
                return@launch
            }
            onLogin(loginInfo)
        }
    }
}
