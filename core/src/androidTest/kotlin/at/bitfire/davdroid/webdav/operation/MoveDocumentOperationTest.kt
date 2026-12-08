/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.provider.DocumentsContract.buildChildDocumentsUri
import at.bitfire.davdroid.R
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class MoveDocumentOperationTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: MoveDocumentOperation

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()


    @Test
    fun testMove_updatesDb() = runTest {
        val source = insertDocument(root, "source", true)
        val file = insertDocument(source, "file.txt", false)
        val destination = insertDocument(root, "destination", true)

        val newId = operation(file.id.toString(), source.id.toString(), destination.id.toString())

        assertSoftly(documentDao.get(newId.toLong()).shouldNotBeNull()) {
            parentId shouldBe destination.id
            name shouldBe "file.txt"
        }
    }

    @Test
    fun testMove_folder_usesTrailingSlashes() = runTest {
        val source = insertDocument(root, "source", true)
        val folder = insertDocument(source, "folder", true)
        val destination = insertDocument(root, "destination", true)

        operation(folder.id.toString(), source.id.toString(), destination.id.toString())

        val move = mockEngine.requestHistory.single()
        assertSoftly {
            move.url.toString() shouldBe "https://mock.example.com/webdav/source/folder/"
            move.headers["Destination"] shouldBe "https://mock.example.com/webdav/destination/folder/"
        }
    }

    @Test
    fun testMove_file_noTrailingSlash() = runTest {
        val source = insertDocument(root, "source", true)
        val file = insertDocument(source, "file.txt", false)
        val destination = insertDocument(root, "destination", true)

        operation(file.id.toString(), source.id.toString(), destination.id.toString())

        val move = mockEngine.requestHistory.single()
        assertSoftly {
            move.url.toString() shouldBe "https://mock.example.com/webdav/source/file.txt"
            move.headers["Destination"] shouldBe "https://mock.example.com/webdav/destination/file.txt"
        }
    }

    @Test
    fun testMove_notifiesDocumentAndBothFolders() = runTest {
        val dst = insertDocument(root, "dst", true)
        val doc = insertDocument(root, "file.txt", false)
        val authority = context.getString(R.string.webdav_authority)
        val docChanged = observeChange(documentUri(doc))
        val srcChanged = observeChange(buildChildDocumentsUri(authority, root.id.toString()))
        val dstChanged = observeChange(buildChildDocumentsUri(authority, dst.id.toString()))

        operation(doc.id.toString(), root.id.toString(), dst.id.toString())

        docChanged.shouldComplete()
        srcChanged.shouldComplete()
        dstChanged.shouldComplete()
    }

}
