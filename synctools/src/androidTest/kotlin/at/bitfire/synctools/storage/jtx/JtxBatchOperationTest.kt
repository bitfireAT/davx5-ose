/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.jtx

import android.accounts.Account
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.BatchOperation
import at.bitfire.synctools.test.BuildConfig
import at.techbee.jtx.JtxContract
import at.techbee.jtx.JtxContract.asSyncAdapter
import org.junit.Test

class JtxBatchOperationTest : JtxProviderTest() {

    private val testAccount = Account(javaClass.name, BuildConfig.APPLICATION_ID)


    @Test
    fun testJtxBoard_OperationsPerYieldPoint_501() {
        val batch = JtxBatchOperation(client)
        val jtxProvider = JtxCollectionProvider(testAccount, client)
        val collectionId = jtxProvider.createCollection(
            contentValuesOf(
            JtxContract.JtxCollection.DISPLAYNAME to javaClass.name
        ))

        try {
            // 501 operations should succeed with JtxBatchOperation
            repeat(501) { idx ->
                batch += BatchOperation.CpoBuilder.newInsert(JtxContract.JtxICalObject.CONTENT_URI.asSyncAdapter(testAccount))
                    .withValue(JtxContract.JtxICalObject.ICALOBJECT_COLLECTIONID, collectionId)
                    .withValue(JtxContract.JtxICalObject.SUMMARY, "Entry $idx")
            }
            batch.commit()
        } finally {
            jtxProvider.deleteCollection(collectionId)
        }
    }

}