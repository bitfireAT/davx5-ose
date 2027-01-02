/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.provider.DocumentsContract.Document
import at.bitfire.davdroid.webdav.FolderRefreshTracker
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import io.ktor.http.ContentType
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class QueryChildDocumentsThumbnailTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: QueryChildDocumentsOperation

    @Inject
    lateinit var refreshTracker: FolderRefreshTracker

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Test
    fun testInvoke_setsThumbnailFlagsFromProviderCapabilities() = runTest {
        val supported = insertDocumentWithMetadata(
            name = "image.jpg",
            size = null,
            mimeType = ContentType.Application.OctetStream,
            eTag = null,
            lastModified = null
        )
        val unsupported = insertDocumentWithMetadata(
            name = "file.txt",
            size = null,
            mimeType = ContentType.Text.Plain,
            eTag = null,
            lastModified = null
        )
        refreshTracker.finishRefresh(root.id, null)
        val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_FLAGS)

        val cursor = operation(root.id.toString(), projection, null)

        cursor.use {
            it.loading shouldBe false
            val flagsById = mutableMapOf<String, Int>()
            while (it.moveToNext()) {
                val id = it.getString(it.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID))
                flagsById[id] = it.getInt(it.getColumnIndexOrThrow(Document.COLUMN_FLAGS))
            }
            flagsById.keys shouldBe setOf(supported.id.toString(), unsupported.id.toString())
            (flagsById.getValue(supported.id.toString()) and Document.FLAG_SUPPORTS_THUMBNAIL) shouldBe Document.FLAG_SUPPORTS_THUMBNAIL
            (flagsById.getValue(unsupported.id.toString()) and Document.FLAG_SUPPORTS_THUMBNAIL) shouldBe 0
        }
    }

}
