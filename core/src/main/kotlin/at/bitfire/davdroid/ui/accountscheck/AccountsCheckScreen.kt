/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.bitfire.davdroid.R
import at.bitfire.davdroid.ui.ExternalUris
import at.bitfire.davdroid.ui.UiUtils.toAnnotatedString
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.AccountStatus
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event.DeleteAccountConfirmed
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event.DeleteAccountDialogDismissed
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UiState
import at.bitfire.davdroid.ui.composable.AppTheme

@Composable
fun AccountsCheckScreen(
    onNavUp: () -> Unit,
    viewModel: AccountsCheckViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AccountsCheckScreen(
        uiState = uiState,
        dispatch = viewModel::event,
        onNavUp = onNavUp
    )
}

@Composable
fun AccountsCheckScreen(
    uiState: UiState,
    dispatch: (Event) -> Unit = {},
    onNavUp: () -> Unit
) {
    AppTheme {
        if (uiState is UiState.Content && uiState.deleteAccountDialog != null) {
            val dialog = uiState.deleteAccountDialog
            DeleteAndroidAccountDialog(
                accountName = dialog.accountName,
                onConfirm = { dispatch(DeleteAccountConfirmed(dialog.account)) },
                onDismiss = { dispatch(DeleteAccountDialogDismissed) }
            )
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onNavUp) {
                            Icon(Icons.AutoMirrored.Default.ArrowBack, stringResource(R.string.navigate_up))
                        }
                    },
                    title = { Text(stringResource(R.string.accounts_check_title)) }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp)
            ) {
                item {
                    Explanation()
                }

                item {
                    HorizontalDivider(Modifier.padding(vertical = 16.dp))
                }

                accountsStatus(uiState, dispatch)
            }
        }
    }
}

@Composable
private fun Explanation() {
    val manualUrl = remember {
        ExternalUris.Manual.baseUrl.buildUpon()
            .appendPath(ExternalUris.Manual.PATH_ACCOUNTS_COLLECTIONS)
            .build()
            .toString()
    }
    Text(
        text = HtmlCompat.fromHtml(
            stringResource(R.string.accounts_check_explanation, stringResource(R.string.app_name), manualUrl),
            HtmlCompat.FROM_HTML_MODE_COMPACT
        ).toAnnotatedString(),
        style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
@Preview
fun AccountsCheckScreen_Preview() {
    AccountsCheckScreen(
        uiState = UiState.Content(
            accountStatuses = listOf(
                AccountStatus.MissingDbAccount(Account("orphan@example.com", "type")),
                AccountStatus.Linked("linked@example.com"),
                AccountStatus.Legacy(Account("legacy@example.com", "type"), isMigrationAllowed = true)
            )
        ),
        onNavUp = {}
    )
}

@Composable
@Preview
fun AccountsCheckScreen_Preview_Empty() {
    AccountsCheckScreen(
        uiState = UiState.Loading,
        onNavUp = {}
    )
}
