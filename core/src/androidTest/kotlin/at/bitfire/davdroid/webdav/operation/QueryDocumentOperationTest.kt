/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import at.bitfire.davdroid.webdav.DocumentProviderUtils.documentUri
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class QueryDocumentOperationTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: QueryDocumentOperation

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()


    @Test
    fun testQueryDocument_setsDocumentNotificationUri() = runTest {
        val doc = insertDocument(root, "file.txt", false)

        val cursor = operation(doc.id.toString(), null)

        cursor.use { it.notificationUri shouldBe documentUri(context, doc.id) }
    }

}
