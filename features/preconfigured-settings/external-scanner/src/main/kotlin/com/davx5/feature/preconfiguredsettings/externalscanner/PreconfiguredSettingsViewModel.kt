/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.externalscanner

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.ui.setup.LoginInfo
import com.davx5.feature.preconfiguredsettings.shared.InvalidPreconfiguredSettingsException
import com.davx5.feature.preconfiguredsettings.shared.LocalizedException
import com.davx5.feature.preconfiguredsettings.shared.PreconfigurationRepository
import com.davx5.feature.preconfiguredsettings.shared.ui.PreconfigurationUiState
import com.davx5.feature.preconfiguredsettings.shared.ui.PreconfiguredSettingsViewModelBase
import dagger.hilt.android.lifecycle.HiltViewModel
import io.ktor.http.parseUrl
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.logging.Level
import java.util.logging.Logger
import com.davx5.feature.preconfiguredsettings.shared.R as sharedR

@HiltViewModel
class PreconfiguredSettingsViewModel @Inject constructor(
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
    logger: Logger,
    preconfigurationRepository: PreconfigurationRepository
) : PreconfiguredSettingsViewModelBase(ioDispatcher, logger, preconfigurationRepository) {

    fun onScanQrCodeFailure() {
        setError(LocalizedException(R.string.preconfigured_settings_external_scanner_error_no_app_found))
    }

    fun handleScanResult(scanResult: String, onLogin: (LoginInfo) -> Unit) {
        val configUrl = extractConfigUrl(scanResult.toUri())
        if (configUrl == null) {
            setError(LocalizedException(sharedR.string.preconfigured_settings_error_no_config_url))
            return
        }

        fetchPreconfiguredSettings(configUrl, onLogin)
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

}
