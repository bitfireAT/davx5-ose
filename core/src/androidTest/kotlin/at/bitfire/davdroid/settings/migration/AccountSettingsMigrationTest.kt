/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings.migration

import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.davdroid.settings.AccountSettings.Companion.CURRENT_VERSION
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_SETTINGS_VERSION
import at.bitfire.davdroid.settings.InMemorySettingsStore
import at.bitfire.davdroid.settings.SettingsManager
import at.bitfire.davdroid.sync.AutomaticSyncManager
import at.bitfire.davdroid.sync.SyncNotificationManager
import at.bitfire.davdroid.sync.account.TestAccount
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidTest
class AccountSettingsMigrationTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    private val store = InMemorySettingsStore()

    @Inject
    lateinit var automaticSyncManager: AutomaticSyncManager

    @Inject
    @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    @Inject
    lateinit var logger: Logger

    @Inject
    lateinit var migrations: Map<Int, @JvmSuppressWildcards Provider<AccountSettingsMigration>>

    @Inject
    lateinit var settingsManager: SettingsManager

    @Inject
    lateinit var syncNotificationManagerFactory: SyncNotificationManager.Factory

    lateinit var accountId: LegacyAccount

    @Before
    fun setUp() {
        hiltRule.inject()

        accountId = LegacyAccount(TestAccount.create(version = 6))
    }

    @After
    fun tearDown() {
        TestAccount.remove(accountId.androidAccount)
    }

    @Test
    fun runAllMigrations() {
        store.putValue(KEY_SETTINGS_VERSION, "6")

        AccountSettings(
            accountId = accountId,
            abortOnMissingMigration = true,
            store = store,
            automaticSyncManager = automaticSyncManager,
            ioDispatcher = ioDispatcher,
            logger = logger,
            migrations = migrations,
            settingsManager = settingsManager,
            syncNotificationManagerFactory = syncNotificationManagerFactory
        )

        assertEquals(CURRENT_VERSION.toString(), store.getValue(KEY_SETTINGS_VERSION))
    }

    @Test
    fun testAbortOnMissingMigration() {
        store.putValue(KEY_SETTINGS_VERSION, "1")

        try {
            AccountSettings(
                accountId = accountId,
                abortOnMissingMigration = true,
                store = store,
                automaticSyncManager = automaticSyncManager,
                ioDispatcher = ioDispatcher,
                logger = logger,
                migrations = migrations,
                settingsManager = settingsManager,
                syncNotificationManagerFactory = syncNotificationManagerFactory
            )
            fail("Expected exception")
        } catch (e: IllegalArgumentException) {
            assertEquals("Missing AccountSettings migration 1 → 2", e.message)
        }
    }
}
