/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared.ui

import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.InsertLink
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import at.bitfire.davdroid.ui.ExternalUris
import at.bitfire.davdroid.ui.composable.Assistant
import at.bitfire.davdroid.ui.setup.LoginInfo
import at.bitfire.davdroid.ui.setup.LoginType
import com.davx5.feature.preconfiguredsettings.shared.LocalizedException
import io.ktor.http.parseUrl
import at.bitfire.davdroid.R as oseR
import com.davx5.feature.preconfiguredsettings.shared.R as sharedR

abstract class PreconfiguredSettingsLoginBase<VM: PreconfiguredSettingsViewModelBase, ScannerContext>(
    private val vmProvider: @Composable () -> VM,
    private val onScanRequested: (VM, ScannerContext) -> Unit
) : LoginType {

    override val title: Int
        get() = sharedR.string.preconfigured_settings_login_type_preconfigured

    override val helpUrl: Uri
        get() = ExternalUris.Manual.baseUrl.buildUpon()
            .appendPath(ExternalUris.Manual.PATH_INTEGRATION_API)
            .fragment(ExternalUris.Manual.FRAGMENT_JSON_FILE_IMPLICIT_INTENT)
            .build()

    /**
     * Allows to prepare some data which will then be passed to [onScanRequested].
     * Can be used to initialize intent launchers, or whatever data that may be required.
     */
    @Composable
    abstract fun scannerAllocation(viewModel: VM, onLogin: (LoginInfo) -> Unit): ScannerContext

    @Composable
    override fun LoginScreen(
        snackbarHostState: SnackbarHostState,
        initialLoginInfo: LoginInfo,
        onLogin: (LoginInfo) -> Unit
    ) {
        LoginScreen(
            snackbarHostState,
            onLogin
        )
    }

    @Composable
    private fun LoginScreen(
        snackbarHostState: SnackbarHostState,
        onLogin: (LoginInfo) -> Unit,
        viewModel: VM = vmProvider()
    ) {
        val scannerContext = scannerAllocation(viewModel, onLogin)

        val uiState by viewModel.uiState.collectAsState()
        val errorState = uiState.error

        // Handle URL from intent (camera, QR code scanner or other apps)
        // Ex.: davx5://setup?config=https://example.com/config.json
        val activity = LocalActivity.current
        LaunchedEffect(Unit) {
            val intentUri = activity?.intent?.data
            // handle only once (not again after navigating back or on recomposition)
            if (intentUri != null && viewModel.markIntentHandled()) {
                if (intentUri.scheme == "davx5") {
                    val configUrl = intentUri.getQueryParameter("config")
                    if (!configUrl.isNullOrEmpty())
                        viewModel.updateUrl(configUrl)
                }

                // start fetching automatically if the URL is valid
                val configUrl = viewModel.extractConfigUrl(intentUri)
                if (configUrl != null)
                    viewModel.fetchPreconfiguredSettings(configUrl, onLogin)
            }
        }

        val context = LocalContext.current
        LaunchedEffect(errorState) {
            if (errorState != null) {
                val message = if (errorState is LocalizedException) {
                    errorState.localizedMessage(context)
                } else {
                    errorState.localizedMessage ?: errorState.message ?: errorState.toString()
                }

                snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long)
                viewModel.dismissError()
            }
        }

        val isUrlValid = parseUrl(uiState.url) != null
        Assistant(
            nextLabel = stringResource(oseR.string.login_login),
            nextEnabled = isUrlValid,
            onNext = {
                viewModel.fetchPreconfiguredSettings(uiState.url, onLogin)
            }
        ) {
            Column(Modifier.padding(12.dp)) {
                val urlError = uiState.url.isNotBlank() && !isUrlValid

                OutlinedTextField(
                    value = uiState.url,
                    onValueChange = viewModel::updateUrl,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.InsertLink,
                            contentDescription = stringResource(sharedR.string.preconfigured_settings_profile_url)
                        )
                    },
                    supportingText = {
                        val supportingText = if (urlError) {
                            stringResource(oseR.string.webdav_add_mount_url_invalid)
                        } else {
                            stringResource(sharedR.string.preconfigured_settings_profile_url_help)
                        }
                        Text(supportingText)
                    },
                    label = {
                        Text(stringResource(sharedR.string.preconfigured_settings_profile_url))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = urlError
                )

                HorizontalDivider(Modifier.padding(vertical = 12.dp))

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onScanRequested(viewModel, scannerContext)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = stringResource(sharedR.string.preconfigured_settings_scan_qr)
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(stringResource(sharedR.string.preconfigured_settings_scan_qr))
                }

                PreconfigurationOverrideFieldsHelp(uiState)
                PreconfigurationUsernameOverrideField(uiState, viewModel::setUsername)
                PreconfigurationPasswordOverrideField(uiState, viewModel::setPassword)
            }
        }
    }

}
