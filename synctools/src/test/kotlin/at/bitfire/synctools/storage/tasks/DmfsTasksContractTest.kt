/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.tasks

import android.accounts.Account
import android.net.Uri
import at.bitfire.synctools.storage.tasks.DmfsTasksContract.asSyncAdapter
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DmfsTasksContractTest {

    @Test
    fun `asSyncAdapter() appends account and sync adapter parameters`() {
        val account = Account("testName", "testType")
        val baseUri = Uri.parse("test://example.com/")
        baseUri.asSyncAdapter(account) shouldBe Uri.parse("$baseUri?account_name=testName&account_type=testType&caller_is_syncadapter=true")
    }

}
