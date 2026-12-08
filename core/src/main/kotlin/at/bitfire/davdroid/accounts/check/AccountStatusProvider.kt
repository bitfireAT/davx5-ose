/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

import android.accounts.Account
import kotlinx.coroutines.flow.Flow

fun interface AccountStatusProvider {
    fun getAccountStatusFlow(): Flow<Map<Account, AccountStatus>>
}
