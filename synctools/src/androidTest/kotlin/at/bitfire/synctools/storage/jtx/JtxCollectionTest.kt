/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.jtx

import android.accounts.Account
import android.content.ContentUris
import android.content.ContentValues
import android.content.Entity
import android.os.ParcelFileDescriptor
import androidx.core.content.contentValuesOf
import androidx.core.net.toUri
import androidx.test.platform.app.InstrumentationRegistry
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.TaskProvider
import at.bitfire.synctools.test.GrantPermissionOrSkipRule
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import at.techbee.jtx.JtxContract
import at.techbee.jtx.JtxContract.JtxICalObject.Component
import at.techbee.jtx.JtxContract.asSyncAdapter
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test
import java.nio.ByteBuffer

class JtxCollectionTest {

    companion object {

        @JvmField
        @ClassRule
        val permissionRule = GrantPermissionOrSkipRule(TaskProvider.ProviderName.JtxBoard.permissions.toSet())

        private val testAccount = Account(
            JtxCollectionTest::class.java.name,
            JtxContract.JtxCollection.TEST_ACCOUNT_TYPE
        )

        private lateinit var client: LocalStorageClient
        private lateinit var provider: JtxCollectionProvider
        private lateinit var collection: JtxCollection

        @BeforeClass
        @JvmStatic
        fun setUpClass() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val contentProviderClient = context.contentResolver.acquireContentProviderClient(JtxContract.AUTHORITY)!!
            client = LocalStorageClient(contentProviderClient)
            provider = JtxCollectionProvider(testAccount, client)
            collection = provider.createAndGetCollection(contentValuesOf(
                JtxContract.JtxCollection.URL to "https://example.com/test",
                JtxContract.JtxCollection.DISPLAYNAME to "Test Collection",
                JtxContract.JtxCollection.SUPPORTSVTODO to true,
                JtxContract.JtxCollection.SUPPORTSVJOURNAL to true
            ))
        }

        @AfterClass
        @JvmStatic
        fun tearDownClass() {
            collection.delete()
            client.close()
        }

    }

    @After
    fun cleanUp() {
        collection.deleteAllJtxObjects()
    }


    // test helpers

    private fun sampleJtxEntity(summary: String = "Test Object") = JtxEntity(Entity(contentValuesOf(
        JtxContract.JtxICalObject.ICALOBJECT_COLLECTIONID to collection.id,
        JtxContract.JtxICalObject.COMPONENT to Component.VTODO.name,
        JtxContract.JtxICalObject.SUMMARY to summary
    )))

    private fun sampleEntityWithSubValues(summary: String = "Test Object") =
        sampleJtxEntity(summary).apply {
            entity.addSubValue(JtxContract.JtxCategory.CONTENT_URI, contentValuesOf(
                JtxContract.JtxCategory.TEXT to "sample-category"
            ))
        }


    // CRUD JtxObject

    @Test
    fun testAddJtxObject_and_GetJtxObject() {
        val jtxEntity = sampleEntityWithSubValues()

        val id = collection.addJtxObject(jtxEntity)

        val result = collection.getJtxObject(id)!!
        result shouldMatchIgnoringExtraFields jtxEntity.entity
    }

    @Test
    fun testAddJtxObject_withBinaryData() {
        val jtxEntity = JtxEntity(
            entity = sampleJtxEntity().entity,
            binaryDataRows = listOf(
                BinaryDataRow(
                    uri = JtxContract.JtxAttachment.CONTENT_URI,
                    values = contentValuesOf(
                        JtxContract.JtxAttachment.URI to null,
                        JtxContract.JtxAttachment.BINARY to null,
                        JtxContract.JtxAttachment.FMTTYPE to "text/plain",
                        JtxContract.JtxAttachment.FILENAME to "hello.txt",
                        JtxContract.JtxAttachment.OTHER to null
                    ),
                    binaryData = ByteBuffer.wrap("Hello, world!".toByteArray())
                )
            )
        )

        val id = collection.addJtxObject(jtxEntity)

        val jtxObject = collection.getJtxObject(id)!!
        val attachmentSubValue = jtxObject.subValues.first { it.uri.equals(JtxContract.JtxAttachment.CONTENT_URI) }
        val uri = attachmentSubValue.values.getAsString(JtxContract.JtxAttachment.URI).toUri()
        uri.scheme shouldBe "content"
        val attachmentData = fetchAttachmentData(attachmentSubValue)
        attachmentData shouldBe "Hello, world!"
    }

    @Test
    fun testAddJtxObjects() {
        val jtxEntityOne = sampleEntityWithSubValues("Object 1")
        val jtxEntityTwo = sampleEntityWithSubValues("Object 2")

        val idOne = collection.addJtxObjects(listOf(jtxEntityOne, jtxEntityTwo))

        collection.countJtxObjects(where = null, whereArgs = null) shouldBe 2
        val jtxObjectOne = collection.getJtxObject(idOne)
        jtxObjectOne.shouldNotBeNull().entityValues.getAsString(JtxContract.JtxICalObject.SUMMARY) shouldBe "Object 1"
    }

    @Test
    fun testAddJtxObjects_withBinaryData() {
        val jtxEntityOne = JtxEntity(
            entity = sampleJtxEntity("One").entity,
            binaryDataRows = listOf(
                BinaryDataRow(
                    uri = JtxContract.JtxAttachment.CONTENT_URI,
                    values = contentValuesOf(
                        JtxContract.JtxAttachment.URI to null,
                        JtxContract.JtxAttachment.BINARY to null,
                        JtxContract.JtxAttachment.FMTTYPE to "text/plain",
                        JtxContract.JtxAttachment.FILENAME to "one.txt",
                        JtxContract.JtxAttachment.OTHER to null
                    ),
                    binaryData = ByteBuffer.wrap("ONE".toByteArray())
                )
            )
        )
        val jtxEntityTwo = JtxEntity(
            entity = sampleJtxEntity("Two").entity,
            binaryDataRows = listOf(
                BinaryDataRow(
                    uri = JtxContract.JtxAttachment.CONTENT_URI,
                    values = contentValuesOf(
                        JtxContract.JtxAttachment.URI to null,
                        JtxContract.JtxAttachment.BINARY to null,
                        JtxContract.JtxAttachment.FMTTYPE to "text/plain",
                        JtxContract.JtxAttachment.FILENAME to "two.txt",
                        JtxContract.JtxAttachment.OTHER to null
                    ),
                    binaryData = ByteBuffer.wrap("TWO".toByteArray())
                )
            )
        )

        val id = collection.addJtxObjects(listOf(jtxEntityOne, jtxEntityTwo))

        val jtxObjectOne = collection.getJtxObject(id)!!
        val attachmentOne = jtxObjectOne.subValues.first { it.uri.equals(JtxContract.JtxAttachment.CONTENT_URI) }
        val uriOne = attachmentOne.values.getAsString(JtxContract.JtxAttachment.URI).toUri()
        uriOne.scheme shouldBe "content"
        val attachmentDataOne = fetchAttachmentData(attachmentOne)
        attachmentDataOne shouldBe "ONE"
        val jtxObjectTwo = collection.findJtxObject(
            where = "${JtxContract.JtxICalObject.SUMMARY} = ?",
            whereArgs = arrayOf("Two")
        )!!
        val attachmentTwo = jtxObjectTwo.subValues.first { it.uri.equals(JtxContract.JtxAttachment.CONTENT_URI) }
        val uriTwo = attachmentTwo.values.getAsString(JtxContract.JtxAttachment.URI).toUri()
        uriTwo.scheme shouldBe "content"
        val attachmentDataTwo = fetchAttachmentData(attachmentTwo)
        attachmentDataTwo shouldBe "TWO"
    }

    @Test
    fun testAddJtxObjects_emptyList_throws() {
        shouldThrowWithMessage<IllegalArgumentException>("jtxEntities must not be empty") {
            collection.addJtxObjects(emptyList())
        }
    }

    @Test
    fun testCountJtxObjects_empty() {
        collection.countJtxObjects(null, null) shouldBe 0
    }

    @Test
    fun testCountJtxObjects_withJtxObjects() {
        collection.addJtxObject(sampleJtxEntity("Object 1"))
        collection.addJtxObject(sampleJtxEntity("Object 2"))

        collection.countJtxObjects(null, null) shouldBe 2
    }

    @Test
    fun testCountJtxObjects_filterMatch() {
        collection.addJtxObject(sampleJtxEntity("Object A"))
        collection.addJtxObject(sampleJtxEntity("Object B"))

        collection.countJtxObjects(
            "${JtxContract.JtxICalObject.SUMMARY}=?",
            arrayOf("Object A")
        ) shouldBe 1
    }

    @Test
    fun testCountJtxObjects_filterNoMatch() {
        collection.addJtxObject(sampleJtxEntity("Object A"))

        collection.countJtxObjects(
            "${JtxContract.JtxICalObject.SUMMARY}=?",
            arrayOf("Does Not Exist")
        ) shouldBe 0
    }

    @Test
    fun testFindJtxObject_notFound() {
        collection.findJtxObject(
            "${JtxContract.JtxICalObject.SUMMARY}=?",
            arrayOf("Does Not Exist")
        ).shouldBeNull()
    }

    @Test
    fun testFindJtxObject_found() {
        val jtxEntity = sampleJtxEntity("Test Object")
        collection.addJtxObject(jtxEntity)

        val result = collection.findJtxObject(
            "${JtxContract.JtxICalObject.SUMMARY}=?",
            arrayOf("Test Object")
        )

        result.shouldNotBeNull() shouldMatchIgnoringExtraFields jtxEntity.entity
    }

    @Test
    fun testFindJtxObjectRow() {
        val id = collection.addJtxObject(sampleJtxEntity("Row Object"))

        val result = collection.findJtxObjectRow(
            arrayOf(JtxContract.JtxICalObject.ID, JtxContract.JtxICalObject.SUMMARY),
            "${JtxContract.JtxICalObject.SUMMARY}=?",
            arrayOf("Row Object")
        )

        assertSoftly(result.shouldNotBeNull()) {
            getAsLong(JtxContract.JtxICalObject.ID) shouldBe id
            getAsString(JtxContract.JtxICalObject.SUMMARY) shouldBe "Row Object"
        }
    }

    @Test
    fun testFindJtxObjectRow_NotExisting() {
        collection.findJtxObjectRow(
            null,
            "${JtxContract.JtxICalObject.SUMMARY}=?",
            arrayOf("Does Not Exist")
        ).shouldBeNull()
    }

    @Test
    fun testGetJtxObjectRow() {
        val id = collection.addJtxObject(sampleJtxEntity("Row Object by ID"))

        val result = collection.getJtxObjectRow(id, arrayOf(JtxContract.JtxICalObject.ID, JtxContract.JtxICalObject.SUMMARY))

        assertSoftly(result.shouldNotBeNull()) {
            getAsLong(JtxContract.JtxICalObject.ID) shouldBe id
            getAsString(JtxContract.JtxICalObject.SUMMARY) shouldBe "Row Object by ID"
        }
    }

    @Test
    fun testGetJtxObjectRow_NotExisting() {
        collection.getJtxObjectRow(Long.MAX_VALUE).shouldBeNull()
    }

    @Test
    fun testIterateJtxObjectRows() {
        val id1 = collection.addJtxObject(sampleJtxEntity("Object 1"))
        val id2 = collection.addJtxObject(sampleJtxEntity("Object 2"))

        val result = mutableListOf<ContentValues>()
        collection.iterateJtxObjectRows(
            arrayOf(JtxContract.JtxICalObject.ID, JtxContract.JtxICalObject.SUMMARY),
            null, null
        ) { row ->
            result += row
        }

        result.map { it.getAsLong(JtxContract.JtxICalObject.ID) }.toSet() shouldBe setOf(id1, id2)
        result.map { it.getAsString(JtxContract.JtxICalObject.SUMMARY) }.toSet() shouldBe setOf("Object 1", "Object 2")
    }

    @Test
    fun testIterateJtxObjects() = runTest {
        val id1 = collection.addJtxObject(sampleEntityWithSubValues("Object 1"))
        val id2 = collection.addJtxObject(sampleEntityWithSubValues("Object 2"))

        val result = collection.queryJtxObjects(null, null).toList()

        result.map { it.entityValues.getAsLong(JtxContract.JtxICalObject.ID) }.toSet() shouldBe setOf(id1, id2)
        result.map { it.entityValues.getAsString(JtxContract.JtxICalObject.SUMMARY) }.toSet() shouldBe setOf("Object 1", "Object 2")
        // each entity should have its sub-rows loaded
        result.forEach { it.subValues shouldHaveSize 1 }
    }

    @Test
    fun testUpdateJtxObjectRow() {
        val id = collection.addJtxObject(sampleJtxEntity("Original Title"))

        collection.updateJtxObjectRow(id, contentValuesOf(JtxContract.JtxICalObject.SUMMARY to "Updated Title"))

        collection.getJtxObject(id)!!.entityValues.getAsString(JtxContract.JtxICalObject.SUMMARY) shouldBe "Updated Title"
    }

    @Test
    fun testUpdateJtxObjectRowBatch() {
        val id = collection.addJtxObject(sampleJtxEntity("Original Title"))

        val batch = JtxBatchOperation(client)
        collection.updateJtxObjectRow(id, contentValuesOf(JtxContract.JtxICalObject.SUMMARY to "Batch Updated Title"), batch)
        batch.commit()

        collection.getJtxObject(id)!!.entityValues.getAsString(JtxContract.JtxICalObject.SUMMARY) shouldBe "Batch Updated Title"
    }

    @Test
    fun testUpdateJtxObject() {
        val jtxEntity = sampleEntityWithSubValues("Original Title")
        val id = collection.addJtxObject(jtxEntity)
        // build updated entity: new summary, different category
        val updatedEntity = JtxEntity(Entity(ContentValues(jtxEntity.entity.entityValues).apply {
            put(JtxContract.JtxICalObject.SUMMARY, "New Title")
        }).apply {
            addSubValue(JtxContract.JtxCategory.CONTENT_URI, contentValuesOf(
                JtxContract.JtxCategory.TEXT to "updated-category"
            ))
        })

        collection.updateJtxObject(id, updatedEntity)

        val result = collection.getJtxObject(id)!!
        result shouldMatchIgnoringExtraFields updatedEntity.entity
    }

    @Test
    fun testUpdateJtxObjectRows() {
        val id = collection.addJtxObject(sampleJtxEntity("Original Title"))

        collection.updateJtxObjectRows(
            contentValuesOf(JtxContract.JtxICalObject.SUMMARY to "Bulk Updated"),
            "${JtxContract.JtxICalObject.SUMMARY}=?",
            arrayOf("Original Title")
        )

        collection.getJtxObject(id)!!.entityValues.getAsString(JtxContract.JtxICalObject.SUMMARY) shouldBe "Bulk Updated"
    }

    @Test
    fun testDeleteJtxObject() {
        val id = collection.addJtxObject(sampleJtxEntity())
        collection.getJtxObject(id).shouldNotBeNull()

        collection.deleteJtxObject(id)

        collection.getJtxObject(id).shouldBeNull()
    }

    @Test
    fun testDeleteJtxObject_viaBatch() {
        val id = collection.addJtxObject(sampleJtxEntity())
        collection.getJtxObject(id).shouldNotBeNull()

        val batch = JtxBatchOperation(client)
        collection.deleteJtxObject(id, batch)
        batch.commit()

        collection.getJtxObject(id).shouldBeNull()
    }

    @Test
    fun testDeleteJtxObject_cascadesSubRows() {
        val entity = sampleEntityWithSubValues()
        val id = collection.addJtxObject(entity)
        // verify sub-row was created
        val before = collection.getJtxObject(id)!!
        before.subValues shouldHaveSize 1

        collection.deleteJtxObject(id)

        // object is gone
        collection.getJtxObject(id).shouldBeNull()
        // verify category sub-row was cascade-deleted by the provider
        val remainingCategories = client.query(
                JtxContract.JtxCategory.CONTENT_URI.asSyncAdapter(testAccount),
                arrayOf(JtxContract.JtxCategory.ID),
                "${JtxContract.JtxCategory.ICALOBJECT_ID}=?",
                arrayOf(id.toString()),
                null
            )?.use { it.count } ?: 0
        remainingCategories shouldBe 0
    }

    @Test
    fun testCountJtxObjects_isolatedToCollection() {
        val otherCollection = provider.createAndGetCollection(contentValuesOf(
            JtxContract.JtxCollection.URL to "https://example.com/other",
            JtxContract.JtxCollection.DISPLAYNAME to "Other Collection",
            JtxContract.JtxCollection.SUPPORTSVTODO to true
        ))
        try {
            // object in other collection
            otherCollection.addJtxObject(JtxEntity(Entity(contentValuesOf(
                JtxContract.JtxICalObject.ICALOBJECT_COLLECTIONID to otherCollection.id,
                JtxContract.JtxICalObject.COMPONENT to Component.VTODO.name,
                JtxContract.JtxICalObject.SUMMARY to "Other Object"
            ))))
            // object in our collection
            collection.addJtxObject(sampleJtxEntity())

            collection.countJtxObjects(null, null) shouldBe 1
            otherCollection.countJtxObjects(null, null) shouldBe 1
        } finally {
            otherCollection.delete()
        }
    }


    private fun fetchAttachmentData(attachmentSubValue: Entity.NamedContentValues): String {
        val attachmentUri = ContentUris.withAppendedId(
            JtxContract.JtxAttachment.CONTENT_URI.asSyncAdapter(collection.account),
            attachmentSubValue.values.getAsLong(JtxContract.JtxAttachment.ID)
        )

        return collection.client.openFile(attachmentUri, "r")!!.let { parcelFileDescriptor ->
            ParcelFileDescriptor.AutoCloseInputStream(parcelFileDescriptor).use { inputStream ->
                inputStream.readBytes().decodeToString()
            }
        }
    }
}
