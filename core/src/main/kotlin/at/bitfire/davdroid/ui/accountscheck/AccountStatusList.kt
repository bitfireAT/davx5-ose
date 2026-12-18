/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import at.bitfire.davdroid.R
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.AccountStatus
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event.DeleteAccountClicked
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event.MigrateLegacyAccountClicked
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UiState
import at.bitfire.davdroid.ui.composable.ProgressBar

internal fun LazyListScope.accountsStatus(
    uiState: UiState,
    dispatch: (Event) -> Unit
) {
    item {
        Text(
            text = stringResource(R.string.accounts_check_status),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }

    when (uiState) {
        UiState.Loading -> item {
            ProgressBar(Modifier.fillMaxWidth())
        }
        is UiState.Content -> {
            val accounts = uiState.accountStatuses
            if (accounts.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.accounts_check_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    )
                }
            } else {
                // no keys: a legacy and a DB account can have the same name
                items(accounts) { account ->
                    AccountStatusItem(account, dispatch)
                }
            }
        }
    }
}

@Composable
private fun AccountStatusItem(
    status: AccountStatus,
    dispatch: (Event) -> Unit
) {
    val (description, descriptionColor) = when (status) {
        is AccountStatus.Legacy ->
            stringResource(R.string.accounts_check_legacy_account) to MaterialTheme.colorScheme.secondary
        is AccountStatus.Linked ->
            stringResource(R.string.accounts_check_links_to_db_account) to MaterialTheme.colorScheme.primary
        is AccountStatus.MissingDbAccount ->
            stringResource(R.string.accounts_check_missing_db_account) to MaterialTheme.colorScheme.error
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (status.isProblem) Icons.Default.Warning else Icons.Default.Check,
                contentDescription = null,
                tint = if (status.isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = ICON_TEXT_GAP)
            )

            Column {
                Text(
                    text = status.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = descriptionColor
                )
            }
        }

        if (status is AccountStatus.MissingDbAccount) {
            Button(
                onClick = { dispatch(DeleteAccountClicked(status.account)) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.padding(start = ICON_SIZE + ICON_TEXT_GAP, top = 8.dp)
            ) {
                Text(stringResource(R.string.dialog_delete))
            }
        } else if (status is AccountStatus.Legacy && status.isMigrationAllowed) {
            Button(
                onClick = { dispatch(MigrateLegacyAccountClicked(status.account)) },
                modifier = Modifier.padding(start = ICON_SIZE + ICON_TEXT_GAP, top = 8.dp)
            ) {
                Text(stringResource(R.string.accounts_check_migrate_button))
            }
        }
    }
}

private val ICON_SIZE = 24.dp
private val ICON_TEXT_GAP = 16.dp
