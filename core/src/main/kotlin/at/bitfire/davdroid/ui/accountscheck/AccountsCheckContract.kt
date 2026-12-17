/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import kotlinx.coroutines.flow.Flow

interface AccountsCheckContract {

    interface UseCase {
        fun interface GetAccountStatuses {
            operator fun invoke(): Flow<List<AccountStatus>>
        }

        fun interface DeleteAndroidAccount {
            suspend operator fun invoke(account: Account)
        }

        fun interface MigrateLegacyAccount {
            suspend operator fun invoke(account: Account)
        }
    }

    sealed interface UiState {
        object Loading : UiState

        data class Content(
            val accountStatuses: List<AccountStatus>,
            val deleteAccountDialog: DeleteAccountDialog? = null,
        ) : UiState
    }

    sealed interface Event {
        data class DeleteAccountClicked(val account: Account) : Event
        data class DeleteAccountConfirmed(val account: Account) : Event
        object DeleteAccountDialogDismissed : Event
        data class MigrateLegacyAccountClicked(val account: Account) : Event
    }

    /**
     * Status of a DAVx⁵ account, as shown in the "Android accounts" view.
     */
    sealed interface AccountStatus {

        val name: String

        /** whether the account has a problem that is shown with a warning */
        val isProblem: Boolean
            get() = when (this) {
                is Legacy, is Linked -> false
                is MissingDbAccount -> true
            }

        /** Android account of a legacy account (services reference it by name) */
        data class Legacy(
            val account: Account,
            val isMigrationAllowed: Boolean,
        ): AccountStatus {
            override val name: String
                get() = account.name
        }

        /** Android account that links to an existing DB account */
        data class Linked(
            override val name: String
        ): AccountStatus

        /** Android account that doesn't link to an existing DB account */
        data class MissingDbAccount(
            val account: Account
        ): AccountStatus {
            override val name: String
                get() = account.name
        }
    }

    data class DeleteAccountDialog(
        val account: Account,
        val accountName: String,
    )
}
