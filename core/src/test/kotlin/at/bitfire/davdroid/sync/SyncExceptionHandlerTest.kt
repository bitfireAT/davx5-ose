/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.accounts.Account
import android.os.RemoteException
import at.bitfire.dav4jvm.ktor.exception.DavException
import at.bitfire.dav4jvm.ktor.exception.HttpException
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.permissions.LocalNetworkAccess
import at.bitfire.synctools.storage.LocalStorageException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.junit4.MockKRule
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.IOException
import java.net.ConnectException
import java.security.cert.CertificateException
import java.util.concurrent.CancellationException
import java.util.logging.Logger
import javax.net.ssl.SSLHandshakeException

@RunWith(RobolectricTestRunner::class)
class SyncExceptionHandlerTest {

    @get:Rule
    val mockKRule = MockKRule(this)

    @RelaxedMockK
    lateinit var syncNotificationManager: SyncNotificationManager

    @MockK
    lateinit var syncNotificationManagerFactory: SyncNotificationManager.Factory

    @MockK
    lateinit var localNetworkAccess: LocalNetworkAccess

    private val context = RuntimeEnvironment.getApplication()

    private val collection = Collection(
        id = 1,
        type = Collection.TYPE_CALENDAR,
        url = Url("https://example.com/"),
        displayName = "title"
    )

    @Before
    fun setUp() {
        every { syncNotificationManagerFactory.create(any()) } returns syncNotificationManager
        every { localNetworkAccess.isPermissionMissing() } returns false
        every { localNetworkAccess.isLikelyBlocked(any(), any()) } returns false
    }


    // dismissPreviousErrors()

    @Test
    fun `dismissPreviousErrors() dismisses the local network notification if the permission is granted`() {
        every { localNetworkAccess.isPermissionMissing() } returns false

        handler().dismissPreviousErrors(1L)

        verify(exactly = 1) { syncNotificationManager.dismissCollectionError(1L) }
        verify(exactly = 1) { syncNotificationManager.dismissLocalNetworkPermissionMissing() }
    }

    @Test
    fun `dismissPreviousErrors() keeps the local network notification if the permission is missing`() {
        every { localNetworkAccess.isPermissionMissing() } returns true

        handler().dismissPreviousErrors(1L)

        verify(exactly = 0) { syncNotificationManager.dismissLocalNetworkPermissionMissing() }
    }


    // handleException()

    @Test
    fun `handleException() rethrows`() = runTest {
        val exception = CancellationException()

        shouldThrow<CancellationException> {
            handler().handleException(exception, collection, null, null)
        }

        coVerify(exactly = 0) { syncNotificationManager.notifyException(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `handleException() only logs a rejected certificate`() = runTest {
        val exception = SSLHandshakeException("rejected").apply { initCause(CertificateException()) }

        val result = handler().handleException(exception, collection, null, null)

        result shouldBe SyncExceptionHandler.SyncErrorResult.NoError
        coVerify(exactly = 0) { syncNotificationManager.notifyException(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `handleException() notifies and returns a soft error`() = runTest {
        val exception = IOException("network down")

        val result = handler().handleException(exception, collection, null, null)

        result shouldBe SyncExceptionHandler.SyncErrorResult.SoftError(delayUntil = null)
        coVerify(exactly = 1) {
            syncNotificationManager.notifyException(
                syncDataType = SyncDataType.EVENTS,
                collectionId = 1L,
                message = any(),
                title = "title",
                e = exception,
                local = null,
                remote = null
            )
        }
    }

    @Test
    fun `handleException() asks for the local network permission instead of showing an I-O error`() = runTest {
        val exception = ConnectException("unreachable")
        every { localNetworkAccess.isLikelyBlocked(exception, collection.url) } returns true

        val result = handler().handleException(exception, collection, null, null)

        result shouldBe SyncExceptionHandler.SyncErrorResult.SoftError()
        verify(exactly = 1) { syncNotificationManager.notifyLocalNetworkPermissionMissing() }
        coVerify(exactly = 0) { syncNotificationManager.notifyException(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `handleException() shows the regular I-O error if the local network permission isn't the problem`() = runTest {
        val exception = ConnectException("unreachable")
        every { localNetworkAccess.isLikelyBlocked(exception, collection.url) } returns false

        val result = handler().handleException(exception, collection, null, null)

        result shouldBe SyncExceptionHandler.SyncErrorResult.SoftError(delayUntil = null)
        verify(exactly = 0) { syncNotificationManager.notifyLocalNetworkPermissionMissing() }
        coVerify(exactly = 1) { syncNotificationManager.notifyException(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `handleException() notifies once per account and returns an authentication error`() = runTest {
        val exception = httpException(HttpStatusCode.Unauthorized)

        val result = handler().handleException(exception, collection, null, null)

        result shouldBe SyncExceptionHandler.SyncErrorResult.AuthenticationError
        coVerify(exactly = 1) { syncNotificationManager.notifyAuthenticationFailed() }
        coVerify(exactly = 0) { syncNotificationManager.notifyException(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `handleException() notifies and returns a hard error`() = runTest {
        val exception = RuntimeException("boom")

        val result = handler().handleException(exception, collection, null, null)

        result shouldBe SyncExceptionHandler.SyncErrorResult.HardError
        coVerify(exactly = 1) {
            syncNotificationManager.notifyException(
                syncDataType = SyncDataType.EVENTS,
                collectionId = 1L,
                message = "boom",
                title = "title",
                e = exception,
                local = null,
                remote = null
            )
        }
    }


    // classifySyncException()

    @Test
    fun `classifySyncException() rethrows LocalStorageException with softError = true`() {
        val exception = LocalStorageException(message = null, cause = null, softError = true)

        val action = handler().classifySyncException(exception)

        action shouldBe SyncExceptionHandler.SyncErrorAction.Rethrow(exception)
    }

    @Test
    fun `classifySyncException() rethrows CancellationException`() {
        val exception = CancellationException()

        val action = handler().classifySyncException(exception)

        action shouldBe SyncExceptionHandler.SyncErrorAction.Rethrow(exception)
    }

    @Test
    fun `classifySyncException() logs a warning for SSLHandshakeException caused by a rejected certificate`() {
        val exception = SSLHandshakeException("rejected").apply { initCause(CertificateException()) }

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.LogWarning>()
    }

    @Test
    fun `classifySyncException() treats SSLHandshakeException as soft error`() {
        val exception = SSLHandshakeException("handshake failed")

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.SoftError>()
            .notifyMessage.shouldNotBeNull()
    }

    @Test
    fun `classifySyncException() treats IOException as soft error`() {
        val exception = IOException("network down")

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.SoftError>()
            .notifyMessage.shouldNotBeNull()
    }

    @Test
    fun `classifySyncException() treats UnauthorizedException as authentication error`() = runTest {
        val exception = httpException(HttpStatusCode.Unauthorized)

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.AuthenticationError>()
    }

    @Test
    fun `classifySyncException() treats ServiceUnavailableException as soft error with a delay`() = runTest {
        val exception = httpException(HttpStatusCode.ServiceUnavailable, HttpHeaders.RetryAfter to "60")

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.SoftError>()
            .delayUntil.shouldNotBeNull()
    }

    @Test
    fun `classifySyncException() treats BadGatewayException as soft error with a delay`() = runTest {
        val exception = httpException(HttpStatusCode.BadGateway)

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.SoftError>()
            .delayUntil.shouldNotBeNull()
    }

    @Test
    fun `classifySyncException() treats HttpException as hard error`() = runTest {
        val exception = httpException(HttpStatusCode.BadRequest)

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.HardError>()
    }

    @Test
    fun `classifySyncException() treats DavException as hard error`() {
        val exception = DavException("something went wrong")

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.HardError>()
    }

    @Test
    fun `classifySyncException() treats LocalStorageException as hard error`() {
        val exception = LocalStorageException("provider error")

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.HardError>()
    }

    @Test
    fun `classifySyncException() treats RemoteException as hard error`() {
        val exception = RemoteException("ipc failed")

        val action = handler().classifySyncException(exception)

        action.shouldBeInstanceOf<SyncExceptionHandler.SyncErrorAction.HardError>()
    }

    @Test
    fun `classifySyncException() treats an unclassified exception as hard error`() {
        val exception = RuntimeException("boom")

        val action = handler().classifySyncException(exception)

        action shouldBe SyncExceptionHandler.SyncErrorAction.HardError("Unclassified sync error", "boom")
    }


    private fun handler(dataType: SyncDataType = SyncDataType.EVENTS) = SyncExceptionHandler(
        accountId = LegacyAccount(Account("test@example.com", "test")),
        dataType = dataType,
        context = context,
        logger = Logger.getLogger(javaClass.name),
        localNetworkAccess = localNetworkAccess,
        syncNotificationManagerFactory = syncNotificationManagerFactory
    )

    private suspend fun httpException(status: HttpStatusCode, vararg headers: Pair<String, String>): HttpException =
        HttpClient(MockEngine {
            respond(
                "",
                status,
                headersOf(*headers.map { it.first to listOf(it.second) }.toTypedArray())
            )
        }).use { client ->
            HttpException.fromResponse(client.get("http://example.com"))
        }

}
