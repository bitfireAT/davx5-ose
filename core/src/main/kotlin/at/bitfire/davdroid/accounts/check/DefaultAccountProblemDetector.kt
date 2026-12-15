/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

import at.bitfire.davdroid.accounts.AndroidAccountInfo
import at.bitfire.davdroid.accounts.AndroidAccountManager
import javax.inject.Inject

class DefaultAccountProblemDetector @Inject constructor(
    private val accountStatusMapper: AccountStatusMapper,
    private val androidAccountManager: AndroidAccountManager,
) : AccountProblemDetector {

    override suspend fun accountWithProblemExists(): Boolean {
        return androidAccountManager.getAll().any { androidAccountInfo -> hasProblem(androidAccountInfo) }
    }

    private suspend fun hasProblem(androidAccountInfo: AndroidAccountInfo): Boolean {
        return accountStatusMapper.mapToAccountStatus(androidAccountInfo).isProblem
    }
}
