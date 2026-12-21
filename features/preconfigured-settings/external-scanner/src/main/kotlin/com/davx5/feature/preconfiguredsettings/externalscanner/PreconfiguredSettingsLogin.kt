/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.externalscanner

import android.content.ActivityNotFoundException
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.davx5.feature.preconfiguredsettings.ui.PreconfiguredSettingsLoginBase

object PreconfiguredSettingsLogin : PreconfiguredSettingsLoginBase<PreconfiguredSettingsViewModel, ManagedActivityResultLauncher<Unit, String?>>(
    vmProvider = { hiltViewModel<PreconfiguredSettingsViewModel>() },
    scannerAllocation = { viewModel, onLogin ->
        rememberLauncherForActivityResult(ScanQrCode()) { result ->
            if (result != null) {
                viewModel.handleScanResult(result, onLogin)
            }
        }
    },
    onScanRequested = { viewModel, scanQrCodeLauncher ->
        try {
            scanQrCodeLauncher.launch(Unit)
        } catch (_: ActivityNotFoundException) {
            viewModel.onScanQrCodeFailure()
        }
    }
)
