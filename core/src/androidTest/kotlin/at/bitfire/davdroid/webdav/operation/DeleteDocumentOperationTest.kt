/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import at.bitfire.davdroid.webdav.DocumentProviderUtils.documentUri
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.nulls.shouldBeNull
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class DeleteDocumentOperationTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: DeleteDocumentOperation

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()


    @Test
    fun testDelete_removesDocumentAndNotifiesDocumentUri() = runTest {
        val doc = insertDocument(root, "file.txt", false)
        handler = { respond("", HttpStatusCode.NoContent) }
        val changed = observeChange(documentUri(context, doc.id))

        operation(doc.id.toString())

        changed.changeShouldComplete()
        documentDao.get(doc.id).shouldBeNull()
    }

}
