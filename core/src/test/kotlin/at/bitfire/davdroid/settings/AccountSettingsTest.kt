/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings

import android.accounts.Account
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.settings.AccountSettings.Companion.CREDENTIALS_LOCK
import at.bitfire.davdroid.settings.AccountSettings.Companion.CREDENTIALS_LOCK_AT_LOGIN_AND_SETTINGS
import at.bitfire.davdroid.settings.AccountSettings.Companion.CREDENTIALS_LOCK_NO_LOCK
import at.bitfire.davdroid.settings.AccountSettings.Companion.CURRENT_VERSION
import at.bitfire.davdroid.settings.AccountSettings.Companion.DEFAULT_TIME_RANGE_PAST_DAYS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_AUTH_STATE
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_CERTIFICATE_ALIAS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_CONTACT_GROUP_METHOD
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_DEFAULT_ALARM
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_EVENT_COLORS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_IGNORE_VPNS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_MANAGE_CALENDAR_COLORS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_PASSWORD
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_PRECONFIGURATION_URL
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_SETTINGS_VERSION
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_SHOW_ONLY_PERSONAL
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_SYNC_INTERVAL_ADDRESSBOOKS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_SYNC_INTERVAL_CALENDARS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_SYNC_INTERVAL_TASKS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_TIME_RANGE_PAST_DAYS
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_USERNAME
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_WIFI_ONLY
import at.bitfire.davdroid.settings.AccountSettings.Companion.KEY_WIFI_ONLY_SSIDS
import at.bitfire.davdroid.sync.SyncDataType
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import at.bitfire.synctools.vcard.GroupMethod
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import net.openid.appauth.AuthState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountSettingsTest {

    private val store = InMemorySettingsStore(storage = mapOf(KEY_SETTINGS_VERSION to CURRENT_VERSION.toString()))
    private val settingsManager = mockk<SettingsManager>(relaxed = true)
    private val accountSettings = AccountSettings(
        accountId = LegacyAccount(Account("test", "test")),
        abortOnMissingMigration = false,
        store = store,
        logger = mockk(relaxed = true),
        migrations = emptyMap(),
        settingsManager = settingsManager
    )

    @Test
    fun `credentials() returns stored credentials`() {
        store.putValue(KEY_USERNAME, "username")
        store.putValue(KEY_CERTIFICATE_ALIAS, "certificateAlias")
        store.putSensitiveValue(KEY_PASSWORD, "password".toSensitiveString())

        val result = accountSettings.credentials()

        assertSoftly(result) {
            username shouldBe "username"
            password shouldBe "password".toSensitiveString()
            certificateAlias shouldBe "certificateAlias"
            authState.shouldBeNull()
        }
    }

    @Test
    fun `credentials(credentials) stores credentials`() {
        val credentials = Credentials(
            username = "username",
            password = "password".toSensitiveString(),
            certificateAlias = "certificateAlias"
        )

        accountSettings.credentials(credentials)

        assertSoftly(store) {
            getValue(KEY_USERNAME) shouldBe "username"
            getSensitiveValue(KEY_PASSWORD) shouldBe "password".toSensitiveString()
            getValue(KEY_CERTIFICATE_ALIAS) shouldBe "certificateAlias"
            getValue(KEY_AUTH_STATE).shouldBeNull()
        }
    }

    @Test
    fun `updateAuthState() stores serialized auth state`() {
        val authState = mockk<AuthState> {
            every { jsonSerializeString() } returns "serialized-auth-state"
        }

        accountSettings.updateAuthState(authState)

        store.getValue(KEY_AUTH_STATE) shouldBe "serialized-auth-state"
    }

    @Test
    fun `changingCredentialsAllowed() is true without lock`() {
        every { settingsManager.getIntOrNull(CREDENTIALS_LOCK) } returns CREDENTIALS_LOCK_NO_LOCK

        val result = accountSettings.changingCredentialsAllowed()

        result shouldBe true
    }

    @Test
    fun `changingCredentialsAllowed() is false when locked at login and settings`() {
        every { settingsManager.getIntOrNull(CREDENTIALS_LOCK) } returns CREDENTIALS_LOCK_AT_LOGIN_AND_SETTINGS

        val result = accountSettings.changingCredentialsAllowed()

        result shouldBe false
    }

    @Test
    fun `getSyncInterval() returns stored interval of each data type`() {
        store.putValue(KEY_SYNC_INTERVAL_ADDRESSBOOKS, "1")
        store.putValue(KEY_SYNC_INTERVAL_CALENDARS, "2")
        store.putValue(KEY_SYNC_INTERVAL_TASKS, "3")

        val result = SyncDataType.entries.associateWith { accountSettings.getSyncInterval(it) }

        result shouldBe mapOf(
            SyncDataType.CONTACTS to 1L,
            SyncDataType.EVENTS to 2L,
            SyncDataType.TASKS to 3L
        )
    }

    @Test
    fun `getSyncInterval() returns null for manual sync`() {
        store.putValue(KEY_SYNC_INTERVAL_ADDRESSBOOKS, "-1")

        val result = accountSettings.getSyncInterval(SyncDataType.CONTACTS)

        result shouldBe null
    }

    @Test
    fun `getSyncInterval() without stored interval returns default`() {
        every { settingsManager.getLongOrNull(Settings.DEFAULT_SYNC_INTERVAL) } returns 4L

        val result = accountSettings.getSyncInterval(SyncDataType.CONTACTS)

        result shouldBe 4L
    }

    @Test
    fun `setSyncInterval() stores interval of each data type`() {
        accountSettings.setSyncInterval(SyncDataType.CONTACTS, 1)
        accountSettings.setSyncInterval(SyncDataType.EVENTS, 2)
        accountSettings.setSyncInterval(SyncDataType.TASKS, 3)

        assertSoftly(store) {
            getValue(KEY_SYNC_INTERVAL_ADDRESSBOOKS) shouldBe "1"
            getValue(KEY_SYNC_INTERVAL_CALENDARS) shouldBe "2"
            getValue(KEY_SYNC_INTERVAL_TASKS) shouldBe "3"
        }
    }

    @Test
    fun `setSyncInterval() with null stores manual sync`() {
        accountSettings.setSyncInterval(SyncDataType.CONTACTS, null)

        store.getValue(KEY_SYNC_INTERVAL_ADDRESSBOOKS) shouldBe "-1"
    }

    @Test
    fun `getSyncWifiOnly() returns true from settings provider`() {
        every { settingsManager.containsKey(KEY_WIFI_ONLY) } returns true
        every { settingsManager.getBoolean(KEY_WIFI_ONLY) } returns true

        val result = accountSettings.getSyncWifiOnly()

        result shouldBe true
    }

    @Test
    fun `getSyncWifiOnly() returns false from settings provider`() {
        every { settingsManager.containsKey(KEY_WIFI_ONLY) } returns true
        every { settingsManager.getBoolean(KEY_WIFI_ONLY) } returns false

        val result = accountSettings.getSyncWifiOnly()

        result shouldBe false
    }

    @Test
    fun `getSyncWifiOnly() is true when stored locally`() {
        every { settingsManager.containsKey(KEY_WIFI_ONLY) } returns false
        store.putValue(KEY_WIFI_ONLY, "1")

        val result = accountSettings.getSyncWifiOnly()

        result shouldBe true
    }

    @Test
    fun `getSyncWifiOnly() is false by default`() {
        every { settingsManager.containsKey(KEY_WIFI_ONLY) } returns false

        val result = accountSettings.getSyncWifiOnly()

        result shouldBe false
    }

    @Test
    fun `setSyncWiFiOnly() with true stores 1`() {
        accountSettings.setSyncWiFiOnly(true)

        store.getValue(KEY_WIFI_ONLY) shouldBe "1"
    }

    @Test
    fun `setSyncWiFiOnly() with false removes value`() {
        store.putValue(KEY_WIFI_ONLY, "1")

        accountSettings.setSyncWiFiOnly(false)

        store.getValue(KEY_WIFI_ONLY) shouldBe null
    }

    @Test
    fun `getSyncWifiOnlySSIDs() is null when not restricted to WiFi`() {
        store.putValue(KEY_WIFI_ONLY_SSIDS, "ssid1")

        val result = accountSettings.getSyncWifiOnlySSIDs()

        result shouldBe null
    }

    @Test
    fun `getSyncWifiOnlySSIDs() is null without SSIDs`() {
        store.putValue(KEY_WIFI_ONLY, "1")

        val result = accountSettings.getSyncWifiOnlySSIDs()

        result shouldBe null
    }

    @Test
    fun `getSyncWifiOnlySSIDs() returns stored SSIDs`() {
        store.putValue(KEY_WIFI_ONLY, "1")
        store.putValue(KEY_WIFI_ONLY_SSIDS, "ssid1,ssid2")

        val result = accountSettings.getSyncWifiOnlySSIDs()

        result shouldBe listOf("ssid1", "ssid2")
    }

    @Test
    fun `getSyncWifiOnlySSIDs() prefers SSIDs from settings provider`() {
        store.putValue(KEY_WIFI_ONLY, "1")
        store.putValue(KEY_WIFI_ONLY_SSIDS, "ssid1,ssid2")
        every { settingsManager.containsKey(KEY_WIFI_ONLY_SSIDS) } returns true
        every { settingsManager.getString(KEY_WIFI_ONLY_SSIDS) } returns "ssid3"

        val result = accountSettings.getSyncWifiOnlySSIDs()

        result shouldBe listOf("ssid3")
    }

    @Test
    fun `setSyncWifiOnlySSIDs() stores SSIDs`() {
        accountSettings.setSyncWifiOnlySSIDs(listOf("ssid1", "ssid2"))

        store.getValue(KEY_WIFI_ONLY_SSIDS) shouldBe "ssid1,ssid2"
    }

    @Test
    fun `setSyncWifiOnlySSIDs() with null removes value`() {
        store.putValue(KEY_WIFI_ONLY_SSIDS, "ssid1")

        accountSettings.setSyncWifiOnlySSIDs(null)

        store.getValue(KEY_WIFI_ONLY_SSIDS) shouldBe null
    }

    @Test
    fun `setSyncWifiOnlySSIDs() with empty list removes value`() {
        store.putValue(KEY_WIFI_ONLY_SSIDS, "ssid1")

        accountSettings.setSyncWifiOnlySSIDs(emptyList())

        store.getValue(KEY_WIFI_ONLY_SSIDS) shouldBe null
    }

    @Test
    fun `getIgnoreVpns() returns true from settings provider`() {
        every { settingsManager.getBoolean(KEY_IGNORE_VPNS) } returns true

        val result = accountSettings.getIgnoreVpns()

        result shouldBe true
    }

    @Test
    fun `getIgnoreVpns() returns false from settings provider`() {
        every { settingsManager.getBoolean(KEY_IGNORE_VPNS) } returns false

        val result = accountSettings.getIgnoreVpns()

        result shouldBe false
    }

    @Test
    fun `getIgnoreVpns() is false when 0 is stored`() {
        store.putValue(KEY_IGNORE_VPNS, "0")
        every { settingsManager.getBoolean(KEY_IGNORE_VPNS) } returns true

        val result = accountSettings.getIgnoreVpns()

        result shouldBe false
    }

    @Test
    fun `getIgnoreVpns() is true when 1 is stored`() {
        store.putValue(KEY_IGNORE_VPNS, "1")
        every { settingsManager.getBoolean(KEY_IGNORE_VPNS) } returns false

        val result = accountSettings.getIgnoreVpns()

        result shouldBe true
    }

    @Test
    fun `setIgnoreVpns() with true stores 1`() {
        accountSettings.setIgnoreVpns(true)

        store.getValue(KEY_IGNORE_VPNS) shouldBe "1"
    }

    @Test
    fun `setIgnoreVpns() with false stores 0`() {
        accountSettings.setIgnoreVpns(false)

        store.getValue(KEY_IGNORE_VPNS) shouldBe "0"
    }

    @Test
    fun `getTimeRangePastDays() returns default without stored value`() {
        val result = accountSettings.getTimeRangePastDays()

        result shouldBe DEFAULT_TIME_RANGE_PAST_DAYS
    }

    @Test
    fun `getTimeRangePastDays() returns null for negative value`() {
        store.putValue(KEY_TIME_RANGE_PAST_DAYS, "-1")

        val result = accountSettings.getTimeRangePastDays()

        result shouldBe null
    }

    @Test
    fun `getTimeRangePastDays() returns stored number of days`() {
        store.putValue(KEY_TIME_RANGE_PAST_DAYS, "30")

        val result = accountSettings.getTimeRangePastDays()

        result shouldBe 30
    }

    @Test
    fun `setTimeRangePastDays() stores number of days`() {
        accountSettings.setTimeRangePastDays(30)

        store.getValue(KEY_TIME_RANGE_PAST_DAYS) shouldBe "30"
    }

    @Test
    fun `setTimeRangePastDays() with null stores -1`() {
        accountSettings.setTimeRangePastDays(null)

        store.getValue(KEY_TIME_RANGE_PAST_DAYS) shouldBe "-1"
    }

    @Test
    fun `getDefaultAlarm() returns value from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_DEFAULT_ALARM) } returns 15

        val result = accountSettings.getDefaultAlarm()

        result shouldBe 15
    }

    @Test
    fun `getDefaultAlarm() returns null for -1 from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_DEFAULT_ALARM) } returns -1

        val result = accountSettings.getDefaultAlarm()

        result shouldBe null
    }

    @Test
    fun `getDefaultAlarm() prefers stored value`() {
        every { settingsManager.getIntOrNull(KEY_DEFAULT_ALARM) } returns 15
        store.putValue(KEY_DEFAULT_ALARM, "30")

        val result = accountSettings.getDefaultAlarm()

        result shouldBe 30
    }

    @Test
    fun `setDefaultAlarm() stores value that differs from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_DEFAULT_ALARM) } returns 15

        accountSettings.setDefaultAlarm(30)

        store.getValue(KEY_DEFAULT_ALARM) shouldBe "30"
    }

    @Test
    fun `setDefaultAlarm() removes value that equals settings provider`() {
        every { settingsManager.getIntOrNull(KEY_DEFAULT_ALARM) } returns 15
        store.putValue(KEY_DEFAULT_ALARM, "30")

        accountSettings.setDefaultAlarm(15)

        store.getValue(KEY_DEFAULT_ALARM) shouldBe null
    }

    @Test
    fun `getManageCalendarColors() returns true from settings provider`() {
        every { settingsManager.containsKey(KEY_MANAGE_CALENDAR_COLORS) } returns true
        every { settingsManager.getBoolean(KEY_MANAGE_CALENDAR_COLORS) } returns true

        val result = accountSettings.getManageCalendarColors()

        result shouldBe true
    }

    @Test
    fun `getManageCalendarColors() returns false from settings provider`() {
        every { settingsManager.containsKey(KEY_MANAGE_CALENDAR_COLORS) } returns true
        every { settingsManager.getBoolean(KEY_MANAGE_CALENDAR_COLORS) } returns false

        val result = accountSettings.getManageCalendarColors()

        result shouldBe false
    }

    @Test
    fun `getManageCalendarColors() is true by default`() {
        every { settingsManager.containsKey(KEY_MANAGE_CALENDAR_COLORS) } returns false

        val result = accountSettings.getManageCalendarColors()

        result shouldBe true
    }

    @Test
    fun `getManageCalendarColors() is false when 0 is stored`() {
        every { settingsManager.containsKey(KEY_MANAGE_CALENDAR_COLORS) } returns false
        store.putValue(KEY_MANAGE_CALENDAR_COLORS, "0")

        val result = accountSettings.getManageCalendarColors()

        result shouldBe false
    }

    @Test
    fun `setManageCalendarColors() with true removes value`() {
        store.putValue(KEY_MANAGE_CALENDAR_COLORS, "0")

        accountSettings.setManageCalendarColors(true)

        store.getValue(KEY_MANAGE_CALENDAR_COLORS) shouldBe null
    }

    @Test
    fun `setManageCalendarColors() with false stores 0`() {
        accountSettings.setManageCalendarColors(false)

        store.getValue(KEY_MANAGE_CALENDAR_COLORS) shouldBe "0"
    }

    @Test
    fun `getEventColors() returns true from settings provider`() {
        every { settingsManager.containsKey(KEY_EVENT_COLORS) } returns true
        every { settingsManager.getBoolean(KEY_EVENT_COLORS) } returns true

        val result = accountSettings.getEventColors()

        result shouldBe true
    }

    @Test
    fun `getEventColors() returns false from settings provider`() {
        every { settingsManager.containsKey(KEY_EVENT_COLORS) } returns true
        every { settingsManager.getBoolean(KEY_EVENT_COLORS) } returns false

        val result = accountSettings.getEventColors()

        result shouldBe false
    }

    @Test
    fun `getEventColors() is false by default`() {
        every { settingsManager.containsKey(KEY_EVENT_COLORS) } returns false

        val result = accountSettings.getEventColors()

        result shouldBe false
    }

    @Test
    fun `getEventColors() is true when 1 is stored`() {
        every { settingsManager.containsKey(KEY_EVENT_COLORS) } returns false
        store.putValue(KEY_EVENT_COLORS, "1")

        val result = accountSettings.getEventColors()

        result shouldBe true
    }

    @Test
    fun `setEventColors() with true stores 1`() {
        accountSettings.setEventColors(true)

        store.getValue(KEY_EVENT_COLORS) shouldBe "1"
    }

    @Test
    fun `setEventColors() with false removes value`() {
        store.putValue(KEY_EVENT_COLORS, "1")

        accountSettings.setEventColors(false)

        store.getValue(KEY_EVENT_COLORS) shouldBe null
    }

    @Test
    fun `getGroupMethod() returns GROUP_VCARDS by default`() {
        every { settingsManager.getString(KEY_CONTACT_GROUP_METHOD) } returns null

        val result = accountSettings.getGroupMethod()

        result shouldBe GroupMethod.GROUP_VCARDS
    }

    @Test
    fun `getGroupMethod() returns stored value`() {
        every { settingsManager.getString(KEY_CONTACT_GROUP_METHOD) } returns null
        store.putValue(KEY_CONTACT_GROUP_METHOD, "CATEGORIES")

        val result = accountSettings.getGroupMethod()

        result shouldBe GroupMethod.CATEGORIES
    }

    @Test
    fun `getGroupMethod() prefers value from settings provider`() {
        every { settingsManager.getString(KEY_CONTACT_GROUP_METHOD) } returns "GROUP_VCARDS"
        store.putValue(KEY_CONTACT_GROUP_METHOD, "CATEGORIES")

        val result = accountSettings.getGroupMethod()

        result shouldBe GroupMethod.GROUP_VCARDS
    }

    @Test
    fun `getGroupMethod() returns GROUP_VCARDS for invalid value`() {
        every { settingsManager.getString(KEY_CONTACT_GROUP_METHOD) } returns "INVALID"

        val result = accountSettings.getGroupMethod()

        result shouldBe GroupMethod.GROUP_VCARDS
    }

    @Test
    fun `setGroupMethod() stores value`() {
        accountSettings.setGroupMethod(GroupMethod.CATEGORIES)

        store.getValue(KEY_CONTACT_GROUP_METHOD) shouldBe "CATEGORIES"
    }

    @Test
    fun `getShowOnlyPersonal() is false for 0 from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_SHOW_ONLY_PERSONAL) } returns 0
        store.putValue(KEY_SHOW_ONLY_PERSONAL, "1")

        val result = accountSettings.getShowOnlyPersonal()

        result shouldBe false
    }

    @Test
    fun `getShowOnlyPersonal() is true for 1 from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_SHOW_ONLY_PERSONAL) } returns 1

        val result = accountSettings.getShowOnlyPersonal()

        result shouldBe true
    }

    @Test
    fun `getShowOnlyPersonal() is true when stored locally`() {
        every { settingsManager.getIntOrNull(KEY_SHOW_ONLY_PERSONAL) } returns null
        store.putValue(KEY_SHOW_ONLY_PERSONAL, "1")

        val result = accountSettings.getShowOnlyPersonal()

        result shouldBe true
    }

    @Test
    fun `getShowOnlyPersonal() is false by default`() {
        every { settingsManager.getIntOrNull(KEY_SHOW_ONLY_PERSONAL) } returns null

        val result = accountSettings.getShowOnlyPersonal()

        result shouldBe false
    }

    @Test
    fun `getShowOnlyPersonalLocked() is true for 0 from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_SHOW_ONLY_PERSONAL) } returns 0

        val result = accountSettings.getShowOnlyPersonalLocked()

        result shouldBe true
    }

    @Test
    fun `getShowOnlyPersonalLocked() is true for 1 from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_SHOW_ONLY_PERSONAL) } returns 1

        val result = accountSettings.getShowOnlyPersonalLocked()

        result shouldBe true
    }

    @Test
    fun `getShowOnlyPersonalLocked() is false without value from settings provider`() {
        every { settingsManager.getIntOrNull(KEY_SHOW_ONLY_PERSONAL) } returns null

        val result = accountSettings.getShowOnlyPersonalLocked()

        result shouldBe false
    }

    @Test
    fun `setShowOnlyPersonal() with true stores 1`() {
        accountSettings.setShowOnlyPersonal(true)

        store.getValue(KEY_SHOW_ONLY_PERSONAL) shouldBe "1"
    }

    @Test
    fun `setShowOnlyPersonal() with false removes value`() {
        store.putValue(KEY_SHOW_ONLY_PERSONAL, "1")

        accountSettings.setShowOnlyPersonal(false)

        store.getValue(KEY_SHOW_ONLY_PERSONAL) shouldBe null
    }

    @Test
    fun `initialUserData() without arguments contains only version`() {
        val result = AccountSettings.initialUserData(null, null)

        result shouldBe mapOf(KEY_SETTINGS_VERSION to CURRENT_VERSION.toString())
    }

    @Test
    fun `initialUserData() contains credentials except password`() {
        val credentials = Credentials("username", "password".toSensitiveString(), "alias", AuthState())

        val result = AccountSettings.initialUserData(credentials, null)

        result shouldBe mapOf(
            KEY_SETTINGS_VERSION to CURRENT_VERSION.toString(),
            KEY_USERNAME to "username",
            KEY_CERTIFICATE_ALIAS to "alias",
            KEY_AUTH_STATE to "{}"
        )
    }

    @Test
    fun `initialUserData() contains preconfiguration URL`() {
        val result = AccountSettings.initialUserData(null, "https://example.com")

        result shouldBe mapOf(
            KEY_SETTINGS_VERSION to CURRENT_VERSION.toString(),
            KEY_PRECONFIGURATION_URL to "https://example.com"
        )
    }

}
