/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.externalscanner

import android.content.ActivityNotFoundException
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import at.bitfire.davdroid.ui.setup.LoginInfo
import com.davx5.feature.preconfiguredsettings.shared.ui.PreconfiguredSettingsLoginBase

object PreconfiguredSettingsLogin : PreconfiguredSettingsLoginBase<PreconfiguredSettingsViewModel, ManagedActivityResultLauncher<Unit, String?>>(
    vmProvider = { hiltViewModel<PreconfiguredSettingsViewModel>() },
    onScanRequested = { viewModel, scanQrCodeLauncher ->
        try {
            scanQrCodeLauncher.launch(Unit)
        } catch (_: ActivityNotFoundException) {
            viewModel.onScanQrCodeFailure()
        }
    }
) {
    @Composable
    override fun scannerAllocation(
        viewModel: PreconfiguredSettingsViewModel,
        onConfigUrl: (String) -> Unit,
        onLogin: (LoginInfo) -> Unit
    ): ManagedActivityResultLauncher<Unit, String?> {
        return rememberLauncherForActivityResult(ScanQrCode()) { result ->
            if (result != null) {
                viewModel.handleScanResult(result, onConfigUrl = onConfigUrl, onLogin = onLogin)
            }
        }
    }
}
