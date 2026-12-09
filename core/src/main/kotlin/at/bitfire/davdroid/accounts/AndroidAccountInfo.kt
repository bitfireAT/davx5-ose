/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts

import android.accounts.Account

/**
 * Android account of a legacy account or of a DB account.
 *
 * @param isLegacy           whether [account] is the Android account of a legacy account
 */
data class AndroidAccountInfo(
    val account: Account,
    val isLegacy: Boolean,
)
