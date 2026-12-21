/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

import android.accounts.Account
import at.bitfire.davdroid.accounts.AndroidAccountInfo
import at.bitfire.davdroid.accounts.AndroidAccountManager
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class DefaultAccountProblemDetectorTest {
    private val androidAccountManager = mockk<AndroidAccountManager>()
    private val accountProblemDetector = DefaultAccountProblemDetector(
        accountStatusMapper = AccountStatusMapper(androidAccountManager),
        androidAccountManager = androidAccountManager
    )

    @Test
    fun `empty list of accounts should not report problem`() = runTest {
        setAccounts()

        val result = accountProblemDetector.accountWithProblemExists()

        result.shouldBeFalse()
    }

    @Test
    fun `linked database account should not report problem`() = runTest {
        setAccounts(createDbAccount(isOrphaned = false))

        val result = accountProblemDetector.accountWithProblemExists()

        result.shouldBeFalse()
    }

    @Test
    fun `orphaned database account should report problem`() = runTest {
        setAccounts(createDbAccount(isOrphaned = true))

        val result = accountProblemDetector.accountWithProblemExists()

        result.shouldBeTrue()
    }

    @Test
    fun `legacy account should not report problem`() = runTest {
        setAccounts(createLegacyAccount())

        val result = accountProblemDetector.accountWithProblemExists()

        result.shouldBeFalse()
    }

    @Test
    fun `linked database account and legacy account should not report problem`() = runTest {
        setAccounts(createDbAccount(), createLegacyAccount())

        val result = accountProblemDetector.accountWithProblemExists()

        result.shouldBeFalse()
    }

    @Test
    fun `multiple linked database accounts and single orphaned account should report problem`() = runTest {
        setAccounts(createDbAccount(), createDbAccount(isOrphaned = true), createDbAccount())

        val result = accountProblemDetector.accountWithProblemExists()

        result.shouldBeTrue()
    }


    private fun setAccounts(vararg accounts: AndroidAccountInfo) {
        coEvery { androidAccountManager.getAll() } returns accounts.toList()
    }

    private fun createDbAccount(isOrphaned: Boolean = false): AndroidAccountInfo {
        val account = Account(Random.nextLong().toString(), "irrelevant")

        coEvery { androidAccountManager.isOrphaned(account) } returns isOrphaned

        return AndroidAccountInfo(
            account = account,
            isLegacy = false
        )
    }

    private fun createLegacyAccount(): AndroidAccountInfo {
        return AndroidAccountInfo(
            account = Account(Random.nextLong().toString(), "irrelevant"),
            isLegacy = true
        )
    }
}
