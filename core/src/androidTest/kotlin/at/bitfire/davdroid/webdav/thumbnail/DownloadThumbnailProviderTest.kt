/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.net.ConnectivityManager
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.di.ConnectivityManagerModule
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltAndroidTest
@UninstallModules(ConnectivityManagerModule::class)
class DownloadThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var provider: DownloadThumbnailProvider

    @BindValue
    @JvmField
    val connectivityManager: ConnectivityManager = mockk {
        every { isActiveNetworkMetered } returns false
    }

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Test
    fun getThumbnail_returnsThumbnail_onUnmeteredNetwork() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    createTestJpeg(200, 200),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "image/jpeg")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldNotBeNull()
    }

    @Test
    fun getThumbnail_returnsNull_onMeteredNetwork() = runTest {
        every { connectivityManager.isActiveNetworkMetered } returns true
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    createTestJpeg(200, 200),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "image/jpeg")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
        mockEngine.requestHistory.shouldBeEmpty()
    }

    @Test
    fun getThumbnail_returnsNull_onServerError() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    createTestJpeg(200, 200),
                    HttpStatusCode.InternalServerError,
                    headersOf(HttpHeaders.ContentType, "image/jpeg")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
    }


    // helpers

    private suspend fun insertDocumentWithMetadata(): WebDavDocument {
        val id = documentDao.insert(
            WebDavDocument(
                mountId = root.mountId,
                parentId = root.id,
                name = "image.jpg",
                isDirectory = false,
                size = 1,
                eTag = "test-etag-${System.nanoTime()}",
                lastModified = System.currentTimeMillis()
            )
        )
        return documentDao.get(id)!!
    }

    private fun createTestJpeg(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        return baos.toByteArray()
    }

}
