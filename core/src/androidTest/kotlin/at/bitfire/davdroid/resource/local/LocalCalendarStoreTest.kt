/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.resource.local

import android.Manifest
import android.accounts.Account
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import androidx.core.content.contentValuesOf
import androidx.test.rule.GrantPermissionRule
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.calendar.EventsContract.asSyncAdapter
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class LocalCalendarStoreTest {

    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var localCalendarStore: LocalCalendarStore

    private lateinit var client: LocalStorageClient

    // Local accounts are exempt from the calendar provider's stale-account cleanup
    // (CalendarProvider2.removeStaleAccounts), so the test doesn't race with it.
    private val oldAccount = Account("InitialAccountName", CalendarContract.ACCOUNT_TYPE_LOCAL)
    private val newAccount = Account("ChangedAccountName", CalendarContract.ACCOUNT_TYPE_LOCAL)

    private var calendarId: Long = -1

    @Before
    fun setUp() {
        hiltRule.inject()
        val provider = context.contentResolver.acquireContentProviderClient(CalendarContract.AUTHORITY)!!
        client = LocalStorageClient(provider)
        calendarId = ContentUris.parseId(createCalendarForAccount(oldAccount))
    }

    @After
    fun tearDown() {
        // Plain URI without account parameters: updateAccount() may have moved the calendar
        // to newAccount, and the provider filters deletes by the URI's account parameters.
        client.delete(ContentUris.withAppendedId(Calendars.CONTENT_URI, calendarId), null, null)
        client.close()
    }


    @Test
    fun testUpdateAccount_updatesOwnerAccount() {
        getOwnerAccount() shouldBe oldAccount.name

        localCalendarStore.updateAccount(oldAccount, newAccount, client)

        getOwnerAccount() shouldBe newAccount.name
    }


    // helpers

    private fun createCalendarForAccount(account: Account): Uri =
        client.insert(
            Calendars.CONTENT_URI.asSyncAdapter(account),
            contentValuesOf(
                Calendars.ACCOUNT_NAME to account.name,
                Calendars.ACCOUNT_TYPE to account.type,
                Calendars.OWNER_ACCOUNT to account.name,
                Calendars.VISIBLE to 1,
                Calendars.SYNC_EVENTS to 1,
                Calendars._SYNC_ID to 999,
                Calendars.CALENDAR_DISPLAY_NAME to "displayName"
            )
        )!!

    private fun getOwnerAccount(): String? =
        client.query(
            ContentUris.withAppendedId(Calendars.CONTENT_URI, calendarId).asSyncAdapter(oldAccount),
            arrayOf(Calendars.OWNER_ACCOUNT),
            null,
            null,
            null
        )!!.use { cursor ->
            if (!cursor.moveToNext())
                null
            else
                cursor.getString(0)
        }

}
