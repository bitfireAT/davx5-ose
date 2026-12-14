/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.Manifest
import android.app.NotificationManager
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.repository.AccountRepository
import at.bitfire.davdroid.settings.SettingsManager
import at.bitfire.davdroid.ui.NotificationRegistry
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.mockk.coEvery
import io.mockk.impl.annotations.MockK
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.junit4.MockKRule
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.logging.Logger

@RunWith(RobolectricTestRunner::class)
class SyncNotificationManagerTest {

    @get:Rule
    val mockKRule = MockKRule(this)

    private val accountId = DbAccountId(1)

    @MockK
    lateinit var accountRepository: AccountRepository

    @RelaxedMockK
    lateinit var settingsManager: SettingsManager

    private val context = RuntimeEnvironment.getApplication()
    private val logger = Logger.getLogger(SyncNotificationManagerTest::class.java.name)

    private lateinit var notificationManager: SyncNotificationManager

    private val systemNotifications get() = shadowOf(context.getSystemService(NotificationManager::class.java))

    @Before
    fun setUp() {
        coEvery { accountRepository.getAccountName(accountId) } returns "Test account"
        notificationManager = SyncNotificationManager(
            accountId = accountId,
            accountRepository = accountRepository,
            context = context,
            logger = logger,
            notificationRegistry = NotificationRegistry(context, logger),
            settingsManager = settingsManager
        )
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun `notifyAccountUnavailable() posts a sync error notification tagged with the account`() = runTest {
        notificationManager.notifyAccountUnavailable()

        systemNotifications
            .getNotification(accountTag, NotificationRegistry.NOTIFY_SYNC_ERROR)
            .shouldNotBeNull()
    }

    @Test
    fun `dismissAccountUnavailable() cancels the account notification`() = runTest {
        notificationManager.notifyAccountUnavailable()

        notificationManager.dismissAccountUnavailable()

        systemNotifications
            .getNotification(accountTag, NotificationRegistry.NOTIFY_SYNC_ERROR)
            .shouldBeNull()
    }

    @Test
    fun `notifySoftError() posts a sync error notification tagged with account and data type`() = runTest {
        notificationManager.notifySoftError(SyncDataType.EVENTS)

        systemNotifications
            .getNotification(softErrorTag(SyncDataType.EVENTS), NotificationRegistry.NOTIFY_SYNC_ERROR)
            .shouldNotBeNull()
    }

    @Test
    fun `dismissSoftError() cancels only the soft error notification of the given data type`() = runTest {
        notificationManager.notifySoftError(SyncDataType.CONTACTS)
        notificationManager.notifySoftError(SyncDataType.EVENTS)

        notificationManager.dismissSoftError(SyncDataType.EVENTS)

        systemNotifications
            .getNotification(softErrorTag(SyncDataType.EVENTS), NotificationRegistry.NOTIFY_SYNC_ERROR).shouldBeNull()
        systemNotifications
            .getNotification(softErrorTag(SyncDataType.CONTACTS), NotificationRegistry.NOTIFY_SYNC_ERROR)
            .shouldNotBeNull()
    }

    private val accountTag = "$accountId-account"

    private fun softErrorTag(dataType: SyncDataType) = "$accountId-$dataType"

}
