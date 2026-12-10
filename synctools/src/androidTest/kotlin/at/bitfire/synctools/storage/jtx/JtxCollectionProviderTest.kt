/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.jtx

import android.accounts.Account
import androidx.core.content.contentValuesOf
import androidx.test.platform.app.InstrumentationRegistry
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.TaskProvider
import at.bitfire.synctools.test.GrantPermissionOrSkipRule
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class JtxCollectionProviderTest {

    @get:Rule
    val permissionRule = GrantPermissionOrSkipRule(TaskProvider.ProviderName.JtxBoard.permissions.toSet())

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val testAccount = Account(
        JtxCollectionProviderTest::class.java.name,
        JtxContract.JtxCollection.TEST_ACCOUNT_TYPE
    )

    private lateinit var client: LocalStorageClient
    private lateinit var provider: JtxCollectionProvider

    @Before
    fun setUp() {
        val contentProviderClient = context.contentResolver.acquireContentProviderClient(JtxContract.AUTHORITY)!!
        client = LocalStorageClient(contentProviderClient)
        provider = JtxCollectionProvider(testAccount, client)
    }

    @After
    fun tearDown() {
        provider.findCollections().forEach { collection ->
            collection.delete()
        }
        provider.findCollections().shouldBeEmpty()
        client.close()
    }

    private fun sampleValues(displayName: String = "Test Collection") = contentValuesOf(
        JtxContract.JtxCollection.URL to "https://example.com/test",
        JtxContract.JtxCollection.DISPLAYNAME to displayName,
        JtxContract.JtxCollection.SUPPORTSVTODO to true,
        JtxContract.JtxCollection.SUPPORTSVJOURNAL to true
    )


    @Test
    fun testCreateAndGetCollection() {
        val collection = provider.createAndGetCollection(sampleValues())

        assertSoftly(collection) {
            values.getAsString(JtxContract.JtxCollection.ACCOUNT_NAME) shouldBe testAccount.name
            values.getAsString(JtxContract.JtxCollection.ACCOUNT_TYPE) shouldBe testAccount.type
            url shouldBe "https://example.com/test"
            displayName shouldBe "Test Collection"
        }

        // clean up
        collection.delete() shouldBe 1
    }

    @Test
    fun testFindCollections_empty() {
        provider.findCollections().shouldBeEmpty()
    }

    @Test
    fun testFindCollections_multiple() {
        provider.createCollection(sampleValues("Collection A"))
        provider.createCollection(sampleValues("Collection B"))

        val collections = provider.findCollections()
        collections shouldHaveSize 2
    }

    @Test
    fun testFindCollections_withWhere() {
        provider.createCollection(sampleValues("Collection A"))
        provider.createCollection(sampleValues("Collection B"))

        val collections = provider.findCollections(
            where = "${JtxContract.JtxCollection.DISPLAYNAME} = ?",
            whereArgs = arrayOf("Collection A")
        )
        collections.shouldBeSingle().displayName shouldBe "Collection A"
    }

    @Test
    fun testFindFirstCollection_found() {
        provider.createCollection(sampleValues())

        val collection = provider.findFirstCollection()
        collection.shouldNotBeNull().displayName shouldBe "Test Collection"
    }

    @Test
    fun testFindFirstCollection_notFound() {
        val collection = provider.findFirstCollection()
        collection.shouldBeNull()
    }

    @Test
    fun testGetCollection_found() {
        val id = provider.createCollection(sampleValues())

        val collection = provider.getCollection(id)
        collection.shouldNotBeNull()
        collection.id shouldBe id
        collection.displayName shouldBe "Test Collection"
    }

    @Test
    fun testGetCollection_notFound() {
        val collection = provider.getCollection(Long.MAX_VALUE)
        collection.shouldBeNull()
    }

    @Test
    fun testUpdateCollection() {
        val id = provider.createCollection(sampleValues())

        val updatedRows = provider.updateCollection(id, contentValuesOf(
            JtxContract.JtxCollection.DISPLAYNAME to "Updated Name"
        ))
        updatedRows shouldBe 1

        val updated = provider.getCollection(id)
        updated?.displayName shouldBe "Updated Name"
    }

    @Test
    fun testDeleteCollection() {
        val id = provider.createCollection(sampleValues())
        provider.findCollections() shouldHaveSize 1

        val deletedRows = provider.deleteCollection(id)
        deletedRows shouldBe 1
        provider.findCollections().shouldBeEmpty()
    }

    @Test
    fun testDeleteCollection_viaCollectionObject() {
        val collection = provider.createAndGetCollection(sampleValues())
        collection.delete() shouldBe 1
        provider.findCollections().shouldBeEmpty()
    }

    @Test
    fun testReadWriteCollectionSyncState_null() {
        val id = provider.createCollection(sampleValues())

        provider.writeCollectionSyncState(id, null)
        provider.readCollectionSyncState(id).shouldBeNull()
    }

    @Test
    fun testReadWriteCollectionSyncState_value() {
        val id = provider.createCollection(sampleValues())

        provider.writeCollectionSyncState(id, "ctag-12345")
        provider.readCollectionSyncState(id) shouldBe "ctag-12345"
    }

    @Test
    fun testReadWriteCollectionSyncState_overwrite() {
        val id = provider.createCollection(sampleValues())

        provider.writeCollectionSyncState(id, "ctag-first")
        provider.writeCollectionSyncState(id, "ctag-second")
        provider.readCollectionSyncState(id) shouldBe "ctag-second"
    }

}
