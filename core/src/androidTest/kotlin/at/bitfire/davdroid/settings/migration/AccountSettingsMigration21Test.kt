/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings.migration

import android.accounts.Account
import android.content.ContentResolver
import android.content.Context
import android.content.SyncRequest
import android.os.Bundle
import android.provider.CalendarContract
import androidx.test.filters.SdkSuppress
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.settings.AccountSettingsStore
import at.bitfire.davdroid.sync.account.TestAccount
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit4.MockKRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.AfterClass
import org.junit.Assume
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import java.util.logging.Logger
import javax.inject.Inject

@HiltAndroidTest
class AccountSettingsMigration21Test {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @get:Rule
    val mockKRule = MockKRule(this)

    @BindValue
    @MockK
    lateinit var androidAccountManager: AndroidAccountManager

    @Inject
    lateinit var migration: AccountSettingsMigration21

    @Inject
    @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var logger: Logger

    lateinit var account: Account
    lateinit var accountId: AccountId
    val authority = CalendarContract.AUTHORITY

    private val inPendingState = MutableStateFlow(false)
    private var statusChangeListener: Any? = null

    @MockK
    private lateinit var store: AccountSettingsStore

    @Before
    fun setUp() {
        hiltRule.inject()

        account = TestAccount.create()
        accountId = LegacyAccount(account)

        // Enable sync globally and for the test account
        ContentResolver.setIsSyncable(account, authority, 1)

        // Start hot flow
        registerSyncStateObserver()

        every { androidAccountManager.getAndroidAccountOrThrow(accountId) } returns account
    }

    @After
    fun tearDown() {
        unregisterSyncStateObserver()
        TestAccount.remove(account)
    }


    @SdkSuppress(minSdkVersion = 34)
    @Test
    fun testCancelsSyncAndClearsPendingState() = runBlocking<Unit> {
        ContentResolver.requestSync(syncRequest())

        // Skip when the environment doesn't reach the forever-pending state in time
        // (e.g. slow CI emulator); withTimeout would fail the test before assumeTrue.
        val pendingReached = withTimeoutOrNull(10_000) {
            inPendingState.first { it }
        }
        Assume.assumeTrue(pendingReached == true)

        migration.migrate(accountId, store)

        // The framework processes the migration's request/cancel calls asynchronously and the
        // pending flag can flip back transiently, so wait until it stays cleared.
        withTimeout(10_000) {
            inPendingState.debounce(1_000).first { !it }
        }
        ContentResolver.isSyncPending(account, authority) shouldBe false
    }


    // helpers

    private fun syncRequest() = SyncRequest.Builder()
        .setSyncAdapter(account, authority)
        .syncOnce()
        .setExtras(Bundle())    // needed for Android 9
        .setExpedited(true)     // sync request will be scheduled at the front of the sync request queue
        .setManual(true)        // equivalent of setting both SYNC_EXTRAS_IGNORE_SETTINGS and SYNC_EXTRAS_IGNORE_BACKOFF
        .build()

    private fun registerSyncStateObserver() {
        // listener pushes updates immediately when sync status changes
        statusChangeListener = ContentResolver.addStatusChangeListener(
            ContentResolver.SYNC_OBSERVER_TYPE_PENDING or ContentResolver.SYNC_OBSERVER_TYPE_ACTIVE
        ) {
            inPendingState.tryEmit(ContentResolver.isSyncPending(account, authority))
        }

        // Emit initial state
        inPendingState.tryEmit(ContentResolver.isSyncPending(account, authority))
    }

    private fun unregisterSyncStateObserver() {
        statusChangeListener?.let { ContentResolver.removeStatusChangeListener(it) }
    }

    companion object {

        var globalAutoSyncBeforeTest = false

        @BeforeClass
        @JvmStatic
        fun before() {
            globalAutoSyncBeforeTest = ContentResolver.getMasterSyncAutomatically()

            // We'll request syncs explicitly and with SYNC_EXTRAS_IGNORE_SETTINGS
            ContentResolver.setMasterSyncAutomatically(false)
        }

        @AfterClass
        @JvmStatic
        fun after() {
            ContentResolver.setMasterSyncAutomatically(globalAutoSyncBeforeTest)
        }

    }

}
