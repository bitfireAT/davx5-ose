/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import io.kotest.matchers.shouldBe
import io.ktor.http.ContentType
import org.junit.Test

class ThumbnailProviderTest {

    @Test
    fun `supports() matches extension case-insensitively`() {
        val provider = FakeThumbnailProvider(supportedFileExtensions = setOf(".jpg"))
        val doc = thumbnailDocument(name = "PHOTO.JPG", mimeType = null)

        val result = provider.supports(doc)

        result shouldBe true
    }

    @Test
    fun `supports() matches MIME type without a matching extension`() {
        val provider = FakeThumbnailProvider(supportedMimeTypes = setOf(ContentType.Image.JPEG))
        val doc = thumbnailDocument(name = "file.bin", mimeType = ContentType.parse("image/jpeg; charset=binary"))

        val result = provider.supports(doc)

        result shouldBe true
    }

    @Test
    fun `supports() accepts when both metadata values match`() {
        val provider = FakeThumbnailProvider(
            supportedFileExtensions = setOf(".jpg"),
            supportedMimeTypes = setOf(ContentType.Image.JPEG)
        )
        val doc = thumbnailDocument(name = "photo.jpg", mimeType = ContentType.Image.JPEG)

        val result = provider.supports(doc)

        result shouldBe true
    }

    @Test
    fun `supports() accepts octet-stream when extension matches`() {
        val provider = FakeThumbnailProvider(supportedFileExtensions = setOf(".jpg"))
        val doc = thumbnailDocument(name = "photo.jpg", mimeType = ContentType.Application.OctetStream)

        val result = provider.supports(doc)

        result shouldBe true
    }

    @Test
    fun `supports() accepts either metadata when they conflict`() {
        val provider = FakeThumbnailProvider(supportedFileExtensions = setOf(".jpg"))
        val doc = thumbnailDocument(name = "photo.jpg", mimeType = ContentType.Video.MP4)

        val result = provider.supports(doc)

        result shouldBe true
    }

    @Test
    fun `supports() rejects when neither metadata value matches`() {
        val provider = FakeThumbnailProvider(
            supportedFileExtensions = setOf(".jpg"),
            supportedMimeTypes = setOf(ContentType.Image.JPEG)
        )
        val doc = thumbnailDocument(name = "file.txt", mimeType = ContentType.Text.Plain)

        val result = provider.supports(doc)

        result shouldBe false
    }

}
