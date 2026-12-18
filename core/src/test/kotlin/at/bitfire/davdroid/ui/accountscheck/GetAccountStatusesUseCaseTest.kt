/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import app.cash.turbine.test
import at.bitfire.davdroid.accounts.check.AccountStatus
import at.bitfire.davdroid.accounts.check.AccountStatusProvider
import at.bitfire.davdroid.ui.NotificationRegistry
import com.davx5.feature.featureflags.api.FeatureFlag
import com.davx5.feature.featureflags.api.FeatureFlags
import com.davx5.feature.featureflags.api.FeatureFlagsProvider
import com.davx5.feature.featureflags.migratelegacyaccounts.api.MigrateLegacyAccounts
import io.kotest.matchers.collections.shouldContainExactly
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.AccountStatus as UiAccountStatus

@RunWith(RobolectricTestRunner::class)
class GetAccountStatusesUseCaseTest {
    private val accountStatusFlow = MutableStateFlow<Map<Account, AccountStatus>>(emptyMap())
    private val accountStatusProvider = AccountStatusProvider { accountStatusFlow }

    private val featureFlagsProvider = FeatureFlagsProvider { name ->
        require(name == FeatureFlags.MigrateLegacyAccounts)
        object : FeatureFlag {
            override val name = FeatureFlags.MigrateLegacyAccounts
            override val isEnabled = false
        }
    }

    private val notificationRegistry = mockk<NotificationRegistry> {
        every { cancelAccountsCheck() } returns Unit
    }

    private val getAccountStatuses = GetAccountStatusesUseCase(
        accountStatusProvider,
        featureFlagsProvider,
        notificationRegistry,
    )

    @Test
    fun `AccountStatus_Legacy maps to UiAccountStatus_Legacy`() = runTest {
        setAccountStatuses(legacyAccount("Legacy"))

        getAccountStatuses().test {
            awaitItem().shouldContainExactly(
                UiAccountStatus.Legacy(account = Account("Legacy", "irrelevant"), isMigrationAllowed = false)
            )
        }
    }

    @Test
    fun `AccountStatus_Linked maps to UiAccountStatus_Linked`() = runTest {
        setAccountStatuses(linkedDbAccount("Linked"))

        getAccountStatuses().test {
            awaitItem().shouldContainExactly(UiAccountStatus.Linked("Linked"))
        }
    }

    @Test
    fun `AccountStatus_Orphaned maps to UiAccountStatus_MissingDbAccount`() = runTest {
        val orphaned = orphanedDbAccount("Orphaned")
        setAccountStatuses(orphaned)

        getAccountStatuses().test {
            awaitItem().shouldContainExactly(UiAccountStatus.MissingDbAccount(orphaned.first))
        }
    }

    @Test
    fun `account problems notification is cancelled when there are no problems`() = runTest {
        setAccountStatuses(legacyAccount("Legacy"))

        getAccountStatuses().test {
            awaitItem()
        }

        verify { notificationRegistry.cancelAccountsCheck() }
    }

    @Test
    fun `account problems notification is not cancelled while there are problems`() = runTest {
        setAccountStatuses(orphanedDbAccount("Unlinked"))

        getAccountStatuses().test {
            awaitItem()
        }

        verify(exactly = 0) { notificationRegistry.cancelAccountsCheck() }
    }

    @Test
    fun `invoke sorts problems first, then by name`() = runTest {
        setAccountStatuses(
            legacyAccount("c"),
            linkedDbAccount("B"),
            orphanedDbAccount("e"),
            legacyAccount("a")
        )

        getAccountStatuses().test {
            awaitItem().map { it.name }.shouldContainExactly("e", "a", "B", "c")
        }
    }

    private fun legacyAccount(name: String): Pair<Account, AccountStatus> {
        return Account(name, "irrelevant") to AccountStatus.Legacy
    }

    private fun linkedDbAccount(name: String): Pair<Account, AccountStatus> {
        return Account(name, "irrelevant") to AccountStatus.Linked
    }

    private fun orphanedDbAccount(name: String): Pair<Account, AccountStatus> {
        return Account(name, "irrelevant") to AccountStatus.Orphaned
    }

    private fun setAccountStatuses(vararg accountStatusPairs: Pair<Account, AccountStatus>) {
        accountStatusFlow.value = accountStatusPairs.toMap()
    }
}
