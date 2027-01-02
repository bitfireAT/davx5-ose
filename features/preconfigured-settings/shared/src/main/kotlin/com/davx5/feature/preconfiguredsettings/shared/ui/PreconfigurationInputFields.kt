/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import at.bitfire.davdroid.ui.composable.PasswordTextField
import com.davx5.feature.preconfiguredsettings.shared.R as sharedR

@Composable
fun PreconfigurationOverrideFieldsHelp(uiState: PreconfigurationUiState) {
    AnimatedVisibility(
        visible = uiState.askingForUsername || uiState.askingForPassword
    ) {
        Column {
            HorizontalDivider(modifier = Modifier.padding(16.dp))

            Text(
                text = stringResource(sharedR.string.preconfigured_settings_more_info_required),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun PreconfigurationUsernameOverrideField(
    uiState: PreconfigurationUiState,
    onUsernameChange: (String) -> Unit
) {
    AnimatedVisibility(
        visible = uiState.askingForUsername
    ) {
        OutlinedTextField(
            value = uiState.overrideUsername.orEmpty(),
            onValueChange = onUsernameChange,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Person, stringResource(sharedR.string.preconfigured_settings_username_required)) },
            supportingText = {
                Text(stringResource(sharedR.string.preconfigured_settings_username_required_help))
            },
            label = { Text(stringResource(sharedR.string.preconfigured_settings_username_required)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                capitalization = KeyboardCapitalization.None
            )
        )
    }
}

@Composable
fun PreconfigurationPasswordOverrideField(
    uiState: PreconfigurationUiState,
    onPasswordChange: (String) -> Unit
) {
    AnimatedVisibility(
        visible = uiState.askingForPassword
    ) {
        val password = rememberTextFieldState(
            initialText = uiState.overridePassword.orEmpty(),
            initialSelection = TextRange(uiState.overridePassword?.length ?: 0)
        )
        LaunchedEffect(password) {
            snapshotFlow { password.text.toString() }
                .collect { onPasswordChange(it) }
        }
        PasswordTextField(
            password = password,
            labelText = stringResource(sharedR.string.preconfigured_settings_password_required),
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Password, stringResource(sharedR.string.preconfigured_settings_password_required)) },
            supportingText = {
                Text(stringResource(sharedR.string.preconfigured_settings_password_required_help))
            }
        )
    }
}
