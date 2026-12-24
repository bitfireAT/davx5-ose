/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Point
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class VideoThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var provider: VideoThumbnailProvider

    private val httpClient = HttpClient(mockEngine)

    @BindValue
    @JvmField
    val httpClientBuilder: DavHttpClientBuilder = mockk {
        coEvery { build(any(), any()) } returns httpClient
    }

    private val sizeHint = Point(96, 96)


    /** Otherwise, the whole video could be downloaded. */
    @Test
    fun getThumbnail_doesNotDownload_whenRangesNotAdvertised() = runTest {
        handler = {
            respond(
                ByteArray(1000), headers = headersOf(
                    HttpHeaders.AcceptRanges to listOf("none"),
                    HttpHeaders.ContentLength to listOf("1000"),
                    HttpHeaders.ETag to listOf("\"etag\"")
                )
            )
        }
        val doc = insertDocumentWithMetadata(name = "video.mp4")

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        mockEngine.requestHistory.filter { it.method == HttpMethod.Get }.shouldBeEmpty()
    }

    @Test
    fun getThumbnail_returnsNull_andClosesClient_whenHeadFails() = runTest {
        handler = { respond("", HttpStatusCode.NotFound) }
        val doc = insertDocumentWithMetadata(name = "video.mp4")

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        httpClient.isActive shouldBe false
    }

}
