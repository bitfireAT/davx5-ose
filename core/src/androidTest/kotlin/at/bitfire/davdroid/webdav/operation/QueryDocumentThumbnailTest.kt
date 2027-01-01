/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.provider.DocumentsContract.Document
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import io.ktor.http.ContentType
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class QueryDocumentThumbnailTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: QueryDocumentOperation

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Test
    fun testQueryDocument_setsThumbnailFlag_forSupportedExtensionWithOctetStream() = runTest {
        val doc = insertDocumentWithMetadata(
            name = "image.jpg",
            size = null,
            mimeType = ContentType.Application.OctetStream,
            eTag = null,
            lastModified = null
        )
        val projection = arrayOf(Document.COLUMN_FLAGS)

        val cursor = operation(doc.id.toString(), projection)

        cursor.use {
            it.moveToFirst() shouldBe true
            val flags = it.getInt(it.getColumnIndexOrThrow(Document.COLUMN_FLAGS))
            (flags and Document.FLAG_SUPPORTS_THUMBNAIL) shouldBe Document.FLAG_SUPPORTS_THUMBNAIL
        }
    }

    @Test
    fun testQueryDocument_clearsThumbnailFlag_forUnsupportedDocument() = runTest {
        val doc = insertDocumentWithMetadata(
            name = "file.txt",
            size = null,
            mimeType = ContentType.Text.Plain,
            eTag = null,
            lastModified = null
        )
        val projection = arrayOf(Document.COLUMN_FLAGS)

        val cursor = operation(doc.id.toString(), projection)

        cursor.use {
            it.moveToFirst() shouldBe true
            val flags = it.getInt(it.getColumnIndexOrThrow(Document.COLUMN_FLAGS))
            (flags and Document.FLAG_SUPPORTS_THUMBNAIL) shouldBe 0
        }
    }

}
