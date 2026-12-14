/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

import androidx.annotation.WorkerThread

interface AccountProblemDetector {

    @WorkerThread
    fun accountWithProblemExists(): Boolean
}
