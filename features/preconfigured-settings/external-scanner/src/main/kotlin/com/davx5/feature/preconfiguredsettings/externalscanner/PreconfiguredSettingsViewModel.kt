/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.externalscanner

import android.net.Uri
import androidx.core.net.toUri
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.ui.setup.LoginInfo
import com.davx5.feature.preconfiguredsettings.shared.LocalizedException
import com.davx5.feature.preconfiguredsettings.shared.PreconfigurationRepository
import com.davx5.feature.preconfiguredsettings.shared.ui.PreconfiguredSettingsViewModelBase
import dagger.hilt.android.lifecycle.HiltViewModel
import io.ktor.http.parseUrl
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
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
