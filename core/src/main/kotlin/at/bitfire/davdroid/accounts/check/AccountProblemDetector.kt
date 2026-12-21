/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

interface AccountProblemDetector {
    suspend fun accountWithProblemExists(): Boolean
}
