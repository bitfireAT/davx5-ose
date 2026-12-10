/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.contacts

import android.Manifest
import android.accounts.Account
import android.content.ContentProviderClient
import android.content.OperationApplicationException
import android.provider.ContactsContract
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import at.bitfire.synctools.storage.BatchOperation
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.LocalStorageException
import at.bitfire.synctools.test.BuildConfig
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ContactsBatchOperationTest {

    @get:Rule
    val permissionRule = GrantPermissionRule.grant(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.WRITE_CONTACTS
    )

    private val testAccount = Account(javaClass.name, BuildConfig.APPLICATION_ID)

    lateinit var provider: ContentProviderClient
    lateinit var client: LocalStorageClient

    @Before
    fun setUp() {
        provider = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
            .acquireContentProviderClient(ContactsContract.AUTHORITY)!!
        client = LocalStorageClient(provider)
    }

    @After
    fun tearDown() {
        // delete all contacts in test account
        provider.delete(
            ContactsContract.RawContacts.CONTENT_URI,
            "${ContactsContract.RawContacts.ACCOUNT_TYPE}=? AND ${ContactsContract.RawContacts.ACCOUNT_NAME}=?",
            arrayOf(testAccount.type, testAccount.name)
        )
        provider.close()
    }


    @Test
    fun testContactsProvider_OperationsPerYieldPoint_500_WithoutMax() {
        val batch = BatchOperation(client, maxOperationsPerYieldPoint = null)

        // 500 operations should fail with BatchOperation(maxOperationsPerYieldPoint = null) (max. 499)
        repeat(500) { idx ->
            batch += BatchOperation.CpoBuilder.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, testAccount.type)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, testAccount.name)
        }

        shouldThrowWithMessage<LocalStorageException>("Couldn't apply batch operation") {
            batch.commit()
        }.cause.shouldBeInstanceOf<OperationApplicationException>()
    }

    @Test
    fun testContactsProvider_OperationsPerYieldPoint_501() {
        val batch = ContactsBatchOperation(client)

        // 501 operations should succeed with ContactsBatchOperation
        repeat(501) { idx ->
            batch += BatchOperation.CpoBuilder.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, testAccount.type)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, testAccount.name)
        }
        batch.commit()
    }

}