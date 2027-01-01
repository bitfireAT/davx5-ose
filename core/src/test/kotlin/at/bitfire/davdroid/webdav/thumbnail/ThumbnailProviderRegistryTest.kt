/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import io.kotest.matchers.shouldBe
import io.ktor.http.ContentType
import org.junit.Test

class ThumbnailProviderRegistryTest {

    @Test
    fun `providers preserves the supplied order`() {
        val first = FakeThumbnailProvider()
        val second = FakeThumbnailProvider()
        val registry = ThumbnailProviderRegistry(listOf(first, second))

        val result = registry.providers

        result shouldBe listOf(first, second)
    }

    @Test
    fun `supportsAny() is true when only the second provider supports the document`() {
        val doc = thumbnailDocument(name = "photo.jpg", mimeType = null)
        val registry = ThumbnailProviderRegistry(
            listOf(
                FakeThumbnailProvider(),
                FakeThumbnailProvider(supportedFileExtensions = setOf(".jpg"))
            )
        )

        val result = registry.supportsAny(doc)

        result shouldBe true
    }

    @Test
    fun `supportsAny() is false when no provider supports the document`() {
        val doc = thumbnailDocument(name = "file.txt", mimeType = ContentType.Text.Plain)
        val registry = ThumbnailProviderRegistry(
            listOf(
                FakeThumbnailProvider(),
                FakeThumbnailProvider(supportedMimeTypes = setOf(ContentType.Image.JPEG))
            )
        )

        val result = registry.supportsAny(doc)

        result shouldBe false
    }

}
