/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings.migration

import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.di.qualifier.ApplicationScope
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
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import org.junit.After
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
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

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
        val accountSettings = createAccountSettings()

        accountSettings.initialize()

        store.getValue(KEY_SETTINGS_VERSION) shouldBe CURRENT_VERSION.toString()
    }

    @Test
    fun testAbortOnMissingMigration() {
        store.putValue(KEY_SETTINGS_VERSION, "1")
        val accountSettings = createAccountSettings()

        shouldThrowWithMessage<IllegalArgumentException>("Missing AccountSettings migration 1 → 2") {
            accountSettings.initialize()
        }
    }


    private fun createAccountSettings() = AccountSettings(
        accountId = accountId,
        abortOnMissingMigration = true,
        store = store,
        applicationScope = applicationScope,
        automaticSyncManager = automaticSyncManager,
        ioDispatcher = ioDispatcher,
        logger = logger,
        migrations = migrations,
        settingsManager = settingsManager,
        syncNotificationManagerFactory = syncNotificationManagerFactory
    )

}
