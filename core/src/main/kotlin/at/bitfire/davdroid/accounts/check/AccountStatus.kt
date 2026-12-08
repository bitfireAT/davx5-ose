/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

enum class AccountStatus(val isProblem: Boolean) {
    Linked(isProblem = false),
    Orphaned(isProblem = true),
    Legacy(isProblem = false),
}
