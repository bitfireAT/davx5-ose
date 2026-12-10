/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage

import android.content.ContentProviderClient
import android.content.ContentValues
import android.net.Uri
import android.os.DeadObjectException
import android.os.RemoteException
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val URI = Uri.parse("dummy:")
private val CONTENT_VALUES = ContentValues()

@RunWith(RobolectricTestRunner::class)
class LocalStorageClientTest {

    private val provider: ContentProviderClient = mockk()
    private val client = LocalStorageClient(provider)

    @Test
    fun `RemoteException should be wrapped`() {
        val remoteException = RemoteException()
        every { provider.insert(any(), any()) } throws remoteException

        val exception = shouldThrow<LocalStorageException> {
            client.insert(URI, CONTENT_VALUES)
        }

        assertSoftly(exception) {
            cause shouldBeSameInstanceAs remoteException
            softError shouldBe false
        }
    }

    @Test
    fun `DeadObjectException should be wrapped and marked as soft error`() {
        val deadObjectException = DeadObjectException()
        every { provider.insert(any(), any()) } throws deadObjectException

        val exception = shouldThrow<LocalStorageException> {
            client.insert(URI, CONTENT_VALUES)
        }

        assertSoftly(exception) {
            cause shouldBeSameInstanceAs deadObjectException
            softError shouldBe true
        }
    }

    @Test
    fun `RemoteException wrapped in RuntimeException should be wrapped`() {
        val runtimeException = RuntimeException(RemoteException())
        every { provider.insert(any(), any()) } throws runtimeException

        val exception = shouldThrow<LocalStorageException> {
            client.insert(URI, CONTENT_VALUES)
        }

        assertSoftly(exception) {
            cause shouldBeSameInstanceAs runtimeException
            softError shouldBe false
        }
    }

    @Test
    fun `DeadObjectException wrapped in RuntimeException should be wrapped and marked as soft error`() {
        val runtimeException = RuntimeException(DeadObjectException())
        every { provider.insert(any(), any()) } throws runtimeException

        val exception = shouldThrow<LocalStorageException> {
            client.insert(URI, CONTENT_VALUES)
        }

        assertSoftly(exception) {
            cause shouldBeSameInstanceAs runtimeException
            softError shouldBe true
        }
    }

    @Test
    fun `CancellationException should not be wrapped`() {
        val cancellationException = CancellationException()
        every { provider.insert(any(), any()) } throws cancellationException

        val exception = shouldThrowAny {
            client.insert(URI, CONTENT_VALUES)
        }

        exception shouldBeSameInstanceAs cancellationException
    }

    @Test
    fun `Random RuntimeException should not be wrapped`() {
        val runtimeException = RuntimeException()
        every { provider.insert(any(), any()) } throws runtimeException

        val exception = shouldThrowAny {
            client.insert(URI, CONTENT_VALUES)
        }

        exception shouldBeSameInstanceAs runtimeException
    }
}
