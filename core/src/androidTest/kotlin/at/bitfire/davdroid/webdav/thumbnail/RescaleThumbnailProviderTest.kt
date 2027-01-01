/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltAndroidTest
class RescaleThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var provider: RescaleThumbnailProvider

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Test
    fun requiresUnmeteredNetwork_isTrue() {
        provider.requiresUnmeteredNetwork shouldBe true
    }

    @Test
    fun getThumbnail_downloadsFullImageAndRescales() = runTest {
        val jpeg = createTestJpeg(200, 200)
        val doc = insertDocumentWithMetadata(size = jpeg.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(jpeg, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldNotBeNull()
        mockEngine.requestHistory.single().headers[HttpHeaders.Range] shouldBe null
    }

    @Test
    fun getThumbnail_sendsConditionalHeaders() = runTest {
        val jpeg = createTestJpeg(200, 200)
        val doc = insertDocumentWithMetadata(size = jpeg.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(jpeg, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        provider.getThumbnail(doc, Point(96, 96))

        val headers = mockEngine.requestHistory.single().headers
        headers[HttpHeaders.IfMatch] shouldBe "\"${doc.eTag}\""
    }

    @Test
    fun getThumbnail_returnsNull_onPreconditionFailed() = runTest {
        val doc = insertDocumentWithMetadata(size = 1, mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond("", HttpStatusCode.PreconditionFailed)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
    }

    @Test
    fun getThumbnail_returnsNull_onServerError() = runTest {
        val doc = insertDocumentWithMetadata(size = 1, mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond("", HttpStatusCode.InternalServerError)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
    }

    private fun createTestJpeg(width: Int, height: Int, color: Int = Color.BLUE): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        return baos.toByteArray()
    }

}
