/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

import at.bitfire.davdroid.accounts.AndroidAccountInfo
import at.bitfire.davdroid.accounts.AndroidAccountManager
import javax.inject.Inject

/**
 * Maps [AndroidAccountInfo] to [AccountStatus].
 */
class AccountStatusMapper @Inject constructor(
    private val androidAccountManager: AndroidAccountManager,
) {
    suspend fun mapToAccountStatus(androidAccountInfo: AndroidAccountInfo): AccountStatus {
        val account = androidAccountInfo.account
        return when {
            androidAccountInfo.isLegacy -> AccountStatus.Legacy
            androidAccountManager.isOrphaned(account) -> AccountStatus.Orphaned
            else -> AccountStatus.Linked
        }
    }

    fun mapToAccountStatusBlocking(androidAccountInfo: AndroidAccountInfo): AccountStatus {
        val account = androidAccountInfo.account
        return when {
            androidAccountInfo.isLegacy -> AccountStatus.Legacy
            androidAccountManager.isOrphanedBlocking(account) -> AccountStatus.Orphaned
            else -> AccountStatus.Linked
        }
    }
}
