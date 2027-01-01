/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.net.ConnectivityManager
import android.os.CancellationSignal
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.di.ConnectivityManagerModule
import at.bitfire.davdroid.webdav.cache.ThumbnailCache
import at.bitfire.davdroid.webdav.thumbnail.ThumbnailProvider
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.logging.Logger
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltAndroidTest
@UninstallModules(ConnectivityManagerModule::class)
class OpenDocumentThumbnailOperationTest : WebDavOperationTest() {

    @Inject
    lateinit var logger: Logger

    @Inject
    lateinit var operation: OpenDocumentThumbnailOperation

    @Inject
    lateinit var thumbnailCache: ThumbnailCache

    @BindValue
    @JvmField
    val connectivityManager: ConnectivityManager = mockk {
        every { isActiveNetworkMetered } returns false
        every { restrictBackgroundStatus } returns ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED
    }

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Before
    fun clearThumbnailCache() {
        runBlocking {
            thumbnailCache.storage.clear()
        }
    }

    @Test
    fun openDocumentThumbnail_returnsThumbnail() = runTest {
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

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
    }

    @Test
    fun openDocumentThumbnail_skipsUnsupportedProviders() = runTest {
        val doc = insertDocumentWithMetadata()
        val unsupportedProvider = mockProvider(isSupported = false) {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val supportingProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(
            connectivityManager,
            db,
            listOf(unsupportedProvider, supportingProvider),
            logger,
            thumbnailCache
        )

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
        coVerify(exactly = 0) { unsupportedProvider.getThumbnail(any(), any()) }
        coVerify(exactly = 1) { supportingProvider.getThumbnail(any(), any()) }
    }

    @Test
    fun openDocumentThumbnail_returnsNull_whenMeteredAndDataSaverEnabled() = runTest {
        every { connectivityManager.isActiveNetworkMetered } returns true
        every { connectivityManager.restrictBackgroundStatus } returns ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        val doc = insertDocumentWithMetadata()
        val provider = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(connectivityManager, db, listOf(provider), logger, thumbnailCache)

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldBeNull()
        verify(exactly = 0) { provider.supports(any()) }
        coVerify(exactly = 0) { provider.getThumbnail(any(), any()) }
    }

    @Test
    fun openDocumentThumbnail_returnsNull_whenMeteredAndDataSaverWhitelisted() = runTest {
        every { connectivityManager.isActiveNetworkMetered } returns true
        every { connectivityManager.restrictBackgroundStatus } returns ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED
        val doc = insertDocumentWithMetadata()
        val provider = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(connectivityManager, db, listOf(provider), logger, thumbnailCache)

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldBeNull()
        verify(exactly = 0) { provider.supports(any()) }
        coVerify(exactly = 0) { provider.getThumbnail(any(), any()) }
    }

    @Test
    fun openDocumentThumbnail_skipsProvidersRequiringUnmeteredNetwork_whenMetered() = runTest {
        every { connectivityManager.isActiveNetworkMetered } returns true
        val doc = insertDocumentWithMetadata()
        val unmeteredOnlyProvider = mockProvider(requiresUnmeteredNetwork = true) {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val otherProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(
            connectivityManager,
            db,
            listOf(unmeteredOnlyProvider, otherProvider),
            logger,
            thumbnailCache
        )

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
        coVerify(exactly = 0) { unmeteredOnlyProvider.getThumbnail(any(), any()) }
        coVerify(exactly = 1) { otherProvider.getThumbnail(any(), any()) }
    }

    @Test
    fun openDocumentThumbnail_usesAllProviders_whenUnmetered() = runTest {
        every { connectivityManager.restrictBackgroundStatus } returns ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        val doc = insertDocumentWithMetadata()
        val provider = mockProvider(requiresUnmeteredNetwork = true) {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(connectivityManager, db, listOf(provider), logger, thumbnailCache)

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
        coVerify(exactly = 1) { provider.getThumbnail(any(), any()) }
    }

    @Test
    fun openDocumentThumbnail_returnsCachedThumbnail_whenMetered() = runTest {
        val doc = insertDocumentWithMetadata()
        val provider = mockProvider(requiresUnmeteredNetwork = true) {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(connectivityManager, db, listOf(provider), logger, thumbnailCache)
        operation(doc.id.toString(), Point(96, 96), CancellationSignal())
        every { connectivityManager.isActiveNetworkMetered } returns true

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
        coVerify(exactly = 1) { provider.getThumbnail(any(), any()) }
    }

    @Test
    fun openDocumentThumbnail_returnsNull_onServerError() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond("", HttpStatusCode.InternalServerError)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldBeNull()
    }

    @Test
    fun openDocumentThumbnail_returnsNull_whenNoCacheKey() = runTest {
        val id = documentDao.insert(
            WebDavDocument(
                mountId = root.mountId,
                parentId = root.id,
                name = "image.jpg",
                isDirectory = false,
                size = 1
            )
        )
        val doc = documentDao.get(id)!!

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldBeNull()
    }

    @Test
    fun openDocumentThumbnail_returnsNull_whenSignalIsNull() = runTest {
        val doc = insertDocumentWithMetadata()

        val result = operation(doc.id.toString(), Point(96, 96), null)

        result.shouldBeNull()
    }

    @Test
    fun openDocumentThumbnail_continuesToNextProvider_onException() = runTest {
        val doc = insertDocumentWithMetadata()
        val failingProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } throws IOException("provider failed")
        }
        val succeedingProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(
            connectivityManager,
            db,
            listOf(failingProvider, succeedingProvider),
            logger,
            thumbnailCache
        )

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
        coVerifyOrder {
            failingProvider.getThumbnail(any(), any())
            succeedingProvider.getThumbnail(any(), any())
        }
    }

    @Test
    fun openDocumentThumbnail_continuesToNextProvider_onProviderTimeout() = runTest {
        val doc = insertDocumentWithMetadata()
        val slowProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } coAnswers {
                withTimeout(1.milliseconds) { awaitCancellation() }
            }
        }
        val succeedingProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(
            connectivityManager,
            db,
            listOf(slowProvider, succeedingProvider),
            logger,
            thumbnailCache
        )

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
    }

    @Test
    fun openDocumentThumbnail_stopsProviderChain_onCancellation() = runTest {
        val doc = insertDocumentWithMetadata()
        val signal = CancellationSignal()
        val cancelledProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } coAnswers {
                signal.cancel()
                try {
                    awaitCancellation()
                } catch (e: CancellationException) {
                    throw IOException("Read failed", e)     // like a blocking API
                }
            }
        }
        val downloadProvider = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns createTestJpeg(96, 96)
        }
        val operation = OpenDocumentThumbnailOperation(
            connectivityManager,
            db,
            listOf(cancelledProvider, downloadProvider),
            logger,
            thumbnailCache
        )

        val result = operation(doc.id.toString(), Point(96, 96), signal)

        result.shouldBeNull()
        coVerify(exactly = 0) { downloadProvider.getThumbnail(any(), any()) }
    }

    @Test
    fun openDocumentThumbnail_returnsNull_whenAllProvidersReturnNull() = runTest {
        val doc = insertDocumentWithMetadata()
        val provider1 = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns null
        }
        val provider2 = mockProvider {
            coEvery { getThumbnail(any(), any()) } returns null
        }
        val operation = OpenDocumentThumbnailOperation(
            connectivityManager,
            db,
            listOf(provider1, provider2),
            logger,
            thumbnailCache
        )

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldBeNull()
    }

    @Test
    fun openDocumentThumbnail_meteredNetwork_largeImageWithoutEmbeddedThumbnail_returnsNull() = runTest {
        every { connectivityManager.isActiveNetworkMetered } returns true
        val largeJpeg = createLargeTestJpeg()
        val doc = insertDocumentWithMetadata(
            size = largeJpeg.size.toLong(),
            mimeType = io.ktor.http.ContentType.Image.JPEG
        )
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(largeJpeg, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldBeNull()
    }

    @Test
    fun openDocumentThumbnail_unmeteredNetwork_largeImageWithoutEmbeddedThumbnail_fallsBackToRescale() = runTest {
        every { connectivityManager.isActiveNetworkMetered } returns false
        val largeJpeg = createLargeTestJpeg()
        val doc = insertDocumentWithMetadata(
            size = largeJpeg.size.toLong(),
            mimeType = io.ktor.http.ContentType.Image.JPEG
        )
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(largeJpeg, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
    }

    private fun mockProvider(
        isSupported: Boolean = true,
        requiresUnmeteredNetwork: Boolean = false,
        block: ThumbnailProvider.() -> Unit
    ): ThumbnailProvider =
        mockk {
            every { this@mockk.requiresUnmeteredNetwork } returns requiresUnmeteredNetwork
            every { supports(any()) } returns isSupported
            block()
        }

    private fun createTestJpeg(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        return baos.toByteArray()
    }

    /** Creates a JPEG larger than MAX_FETCH_SIZE (128 KB) without an embedded thumbnail. */
    private fun createLargeTestJpeg(): ByteArray {
        val jpeg = createTestJpeg(200, 200)
        return jpeg + ByteArray(128 * 1024 + 1 - jpeg.size)
    }

}
