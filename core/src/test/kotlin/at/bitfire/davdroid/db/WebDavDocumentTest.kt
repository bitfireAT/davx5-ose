/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import android.provider.DocumentsContract.Document
import at.bitfire.davdroid.webdav.DocumentState
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.ktor.http.ContentType
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class WebDavDocumentTest {

    private fun rootDirectory() = WebDavDocument(
        id = 1,
        mountId = 1,
        parentId = null,
        name = "",
        isDirectory = true
    )

    @Test
    fun `toDocumentState() without ETag and lastModified returns null`() {
        val doc = WebDavDocument(mountId = 1, parentId = null, name = "file.txt")

        val result = doc.toDocumentState()

        result.shouldBeNull()
    }

    @Test
    fun `toDocumentState() with ETag returns state with ETag`() {
        val doc = WebDavDocument(mountId = 1, parentId = null, name = "file.txt", eTag = "etag")

        val result = doc.toDocumentState()

        result shouldBe DocumentState(eTag = "etag")
    }

    @Test
    fun `toDocumentState() with lastModified converts epoch milliseconds to Instant`() {
        val doc = WebDavDocument(mountId = 1, parentId = null, name = "file.txt", lastModified = 1234)

        val result = doc.toDocumentState()

        result shouldBe DocumentState(lastModified = Instant.ofEpochMilli(1234))
    }

    @Test
    fun `toDocumentState() with ETag and lastModified returns state with both`() {
        val doc = WebDavDocument(mountId = 1, parentId = null, name = "file.txt", eTag = "etag", lastModified = 1234)

        val result = doc.toDocumentState()

        result shouldBe DocumentState(eTag = "etag", lastModified = Instant.ofEpochMilli(1234))
    }

    @Test
    fun `toBundle() uses displayName as display name`() {
        val doc = WebDavDocument(mountId = 1, parentId = null, name = "g5d5q4edj00n", displayName = "Upload")

        val bundle = doc.toBundle(null, supportsThumbnail = false)

        bundle.getString(Document.COLUMN_DISPLAY_NAME) shouldBe "Upload"
    }

    @Test
    fun `toBundle() without displayName uses name as display name`() {
        val doc = WebDavDocument(mountId = 1, parentId = null, name = "file.txt")

        val bundle = doc.toBundle(null, supportsThumbnail = false)

        bundle.getString(Document.COLUMN_DISPLAY_NAME) shouldBe "file.txt"
    }

    @Test
    fun `toBundle() doesn't set summary`() {
        val doc = WebDavDocument(mountId = 1, parentId = null, name = "g5d5q4edj00n")

        val bundle = doc.toBundle(null, supportsThumbnail = false)

        bundle.getString(Document.COLUMN_SUMMARY).shouldBeNull()
    }

    @Test
    fun `toBundle() for root document offers copy and create, but not delete, move and rename`() {
        val root = rootDirectory()

        val flags = root.toBundle(null, supportsThumbnail = false).getInt(Document.COLUMN_FLAGS)

        flags shouldBe (Document.FLAG_SUPPORTS_COPY or Document.FLAG_DIR_SUPPORTS_CREATE)
    }

    @Test
    fun `toBundle() for non-root document offers delete, move and rename`() {
        val parent = rootDirectory()
        val doc = WebDavDocument(
            id = 2,
            mountId = parent.mountId,
            parentId = parent.id,
            name = "file.txt",
            isDirectory = false
        )

        val flags = doc.toBundle(parent, supportsThumbnail = false).getInt(Document.COLUMN_FLAGS)

        flags shouldBe (Document.FLAG_SUPPORTS_COPY or
                Document.FLAG_SUPPORTS_WRITE or
                Document.FLAG_SUPPORTS_DELETE or
                Document.FLAG_SUPPORTS_MOVE or
                Document.FLAG_SUPPORTS_RENAME)
    }

    @Test
    fun `toBundle() with write-content but without unbind on parent supports rename, but not delete`() {
        val parent = WebDavDocument(id = 1, mountId = 1, parentId = null, name = "", isDirectory = true, mayUnbind = false)
        val doc = WebDavDocument(mountId = 1, parentId = 1, name = "file.txt", mayWriteContent = true)

        val flags = doc.toBundle(parent, supportsThumbnail = false).getInt(Document.COLUMN_FLAGS)

        (flags and Document.FLAG_SUPPORTS_RENAME) shouldBe Document.FLAG_SUPPORTS_RENAME
        (flags and Document.FLAG_SUPPORTS_DELETE) shouldBe 0
    }

    @Test
    fun `toBundle() without write-content and without unbind on parent doesn't support rename`() {
        val parent = WebDavDocument(id = 1, mountId = 1, parentId = null, name = "", isDirectory = true, mayUnbind = false)
        val doc = WebDavDocument(mountId = 1, parentId = 1, name = "file.txt", mayWriteContent = false)

        val flags = doc.toBundle(parent, supportsThumbnail = false).getInt(Document.COLUMN_FLAGS)

        (flags and Document.FLAG_SUPPORTS_RENAME) shouldBe 0
    }

    @Test
    fun `toBundle() with supportsThumbnail adds thumbnail flag for non-directory`() {
        val doc = WebDavDocument(
            mountId = 1,
            parentId = null,
            name = "image.jpg",
            mimeType = ContentType.Image.JPEG
        )

        val flags = doc.toBundle(null, supportsThumbnail = true).getInt(Document.COLUMN_FLAGS)

        (flags and Document.FLAG_SUPPORTS_THUMBNAIL) shouldBe Document.FLAG_SUPPORTS_THUMBNAIL
    }

    @Test
    fun `toBundle() without supportsThumbnail omits thumbnail flag even for image MIME`() {
        val doc = WebDavDocument(
            mountId = 1,
            parentId = null,
            name = "image.jpg",
            mimeType = ContentType.Image.JPEG
        )

        val flags = doc.toBundle(null, supportsThumbnail = false).getInt(Document.COLUMN_FLAGS)

        (flags and Document.FLAG_SUPPORTS_THUMBNAIL) shouldBe 0
    }

    @Test
    fun `toBundle() with supportsThumbnail never adds thumbnail flag for directory`() {
        val doc = rootDirectory().copy(mimeType = ContentType.Image.JPEG)

        val flags = doc.toBundle(null, supportsThumbnail = true).getInt(Document.COLUMN_FLAGS)

        (flags and Document.FLAG_SUPPORTS_THUMBNAIL) shouldBe 0
    }

}
