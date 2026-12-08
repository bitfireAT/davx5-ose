/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import at.bitfire.dav4jvm.ktor.exception.NotFoundException
import at.bitfire.davdroid.webdav.DocumentProviderUtils.documentUri
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.http.withCharset
import io.ktor.utils.io.charsets.Charsets
import kotlinx.coroutines.test.runTest
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class RenameDocumentOperationTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: RenameDocumentOperation

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()


    @Test
    fun testRename_withDifferingDisplayName_proppatchesDisplayName() = runTest {
        val doc = insertDocument(root, "g5d5q4edj00n", true, "Upload")
        handler = { request -> respondProppatch(request) }

        val result = operation(doc.id.toString(), "Photos")

        val request = mockEngine.requestHistory.single()
        assertSoftly {
            result.shouldBeNull()
            request.method.value shouldBe "PROPPATCH"
            request.body.text() shouldContain "displayname"
            request.body.text() shouldContain "Photos"
            assertSoftly(documentDao.get(doc.id).shouldNotBeNull()) {
                name shouldBe "g5d5q4edj00n"
                displayName shouldBe "Photos"
            }
        }
    }

    @Test
    fun testRename_withoutDisplayName_moves() = runTest {
        val doc = insertDocument(root, "file.txt", false)

        val result = operation(doc.id.toString(), "file2.txt")

        val move = mockEngine.requestHistory.single()
        assertSoftly {
            result.shouldBeNull()
            move.method.value shouldBe "MOVE"
            move.headers["Destination"].shouldNotBeNull() shouldEndWith "/file2.txt"
            assertSoftly(documentDao.get(doc.id).shouldNotBeNull()) {
                name shouldBe "file2.txt"
                displayName.shouldBeNull()
            }
        }
    }

    @Test
    fun testRename_withDisplayNameEqualToName_moves() = runTest {
        val doc = insertDocument(root, "file.txt", false, "file.txt")

        operation(doc.id.toString(), "file2.txt")

        assertSoftly {
            mockEngine.requestHistory.map { it.method.value } shouldContainExactly listOf("MOVE")
            assertSoftly(documentDao.get(doc.id).shouldNotBeNull()) {
                name shouldBe "file2.txt"
                displayName.shouldBeNull()
            }
        }
    }

    @Test
    fun testRename_proppatchHttpError_fallsBackToMove() = runTest {
        val doc = insertDocument(root, "g5d5q4edj00n", true, "Upload")
        handler = { request ->
            when (request.method.value) {
                "PROPPATCH" -> respond("", HttpStatusCode.Forbidden)
                else -> respond("", HttpStatusCode.Created)
            }
        }

        operation(doc.id.toString(), "Photos")

        assertSoftly {
            mockEngine.requestHistory.map { it.method.value } shouldContainExactly listOf("PROPPATCH", "MOVE")
            assertSoftly(documentDao.get(doc.id).shouldNotBeNull()) {
                name shouldBe "Photos"
                displayName.shouldBeNull()
            }
        }
    }

    @Test
    fun testRename_proppatchPropstatForbidden_fallsBackToMove() = runTest {
        val doc = insertDocument(root, "g5d5q4edj00n", true, "Upload")
        handler = { request ->
            when (request.method.value) {
                "PROPPATCH" -> respondProppatch(request, HttpStatusCode.Forbidden)
                else -> respond("", HttpStatusCode.Created)
            }
        }

        operation(doc.id.toString(), "Photos")

        assertSoftly {
            mockEngine.requestHistory.map { it.method.value } shouldContainExactly listOf("PROPPATCH", "MOVE")
            assertSoftly(documentDao.get(doc.id).shouldNotBeNull()) {
                name shouldBe "Photos"
                displayName.shouldBeNull()
            }
        }
    }

    @Test
    fun testRename_proppatchNoMultistatus_treatsAsSuccess() = runTest {
        val doc = insertDocument(root, "g5d5q4edj00n", true, "Upload")
        handler = { request ->
            when (request.method.value) {
                "PROPPATCH" -> respond("", HttpStatusCode.NoContent)
                else -> respond("", HttpStatusCode.Created)
            }
        }

        operation(doc.id.toString(), "Photos")

        assertSoftly {
            mockEngine.requestHistory.map { it.method.value } shouldContainExactly listOf("PROPPATCH")
            assertSoftly(documentDao.get(doc.id).shouldNotBeNull()) {
                name shouldBe "g5d5q4edj00n"
                displayName shouldBe "Photos"
            }
        }
    }

    @Test
    fun testRename_resourceGone_throwsNotFound() = runTest {
        val doc = insertDocument(root, "g5d5q4edj00n", true, "Upload")
        handler = { respond("", HttpStatusCode.NotFound) }

        shouldThrow<NotFoundException> { operation(doc.id.toString(), "Photos") }
        mockEngine.requestHistory.map { it.method.value } shouldContainExactly listOf("PROPPATCH", "MOVE")
    }

    @Test
    fun testRename_nameTaken_usesNextName() = runTest {
        handler = { request ->
            if (request.headers["Destination"].orEmpty().endsWith("/new.txt"))
                respond("", HttpStatusCode.PreconditionFailed)
            else
                respond("", HttpStatusCode.Created)
        }
        val doc = insertDocument(root, "old.txt", false)

        operation(doc.id.toString(), "new.txt")

        documentDao.get(doc.id).shouldNotBeNull().name shouldBe "new_1.txt"
    }

    @Test
    fun testRename_folder_usesTrailingSlashes() = runTest {
        val folder = insertDocument(root, "old", true)

        operation(folder.id.toString(), "new")

        val move = mockEngine.requestHistory.single()
        assertSoftly {
            move.url.toString() shouldBe "https://mock.example.com/webdav/old/"
            move.headers["Destination"] shouldBe "https://mock.example.com/webdav/new/"
        }
    }

    @Test
    fun testRename_notifiesDocumentUri() = runTest {
        val doc = insertDocument(root, "file.txt", false)
        val changed = observeChange(documentUri(context, doc.id))

        operation(doc.id.toString(), "file2.txt")

        changed.changeShouldComplete()
    }


    // helpers

    private fun MockRequestHandleScope.respondProppatch(request: HttpRequestData, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(
            "<multistatus xmlns='DAV:'><response><href>${request.url.encodedPath}</href>" +
                    "<propstat><prop><displayname/></prop><status>HTTP/1.1 ${status.value} ${status.description}</status></propstat>" +
                    "</response></multistatus>",
            HttpStatusCode.MultiStatus,
            headersOf(HttpHeaders.ContentType, ContentType.Application.Xml.withCharset(Charsets.UTF_8).toString())
        )

    private fun OutgoingContent.text(): String =
        when (this) {
            is TextContent -> text
            is OutgoingContent.ByteArrayContent -> bytes().decodeToString()
            else -> ""
        }

}
