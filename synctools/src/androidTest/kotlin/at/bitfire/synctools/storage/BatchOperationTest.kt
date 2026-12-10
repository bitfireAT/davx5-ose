/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage

import android.content.ContentProviderClient
import android.os.TransactionTooLargeException
import androidx.core.net.toUri
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

class BatchOperationTest {

    @Test
    fun testSplitLargeTransaction() {
        val provider = mockk<ContentProviderClient>(relaxed = true)
        val client = LocalStorageClient(provider)

        val maxSize = 100
        every { provider.applyBatch(match { it.size > maxSize }) } throws TransactionTooLargeException()

        val batch = BatchOperation(client, null)
        repeat(4*maxSize) {
            batch += BatchOperation.CpoBuilder.newInsert("test://".toUri())
        }
        batch.commit()

        // one too large batch (with 400 operations) +
        // then two still too large batches with 200 operations each +
        // then four batches with 100 operations each
        verify(exactly = 7) { provider.applyBatch(any()) }
    }

    @Test
    fun testSplitLargeTransaction_OneTooBigRow() {
        val provider = mockk<ContentProviderClient>()
        val client = LocalStorageClient(provider)

        every { provider.applyBatch(any()) } throws TransactionTooLargeException()

        val batch = BatchOperation(client, null)
        batch += BatchOperation.CpoBuilder.newInsert("test://".toUri())

        shouldThrowWithMessage<LocalStorageException>("Can't transfer data to content provider (too large data row can't be split)") {
            batch.commit()
        }
    }

}