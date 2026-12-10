/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import at.bitfire.dav4jvm.ktor.exception.HttpException
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.di.qualifier.ApplicationScope
import at.bitfire.davdroid.webdav.DocumentsCursor
import at.bitfire.davdroid.webdav.FolderRefreshTracker
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.withCharset
import io.ktor.utils.io.charsets.Charsets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class QueryChildDocumentsOperationTest : WebDavOperationTest() {

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    @Inject
    lateinit var operation: QueryChildDocumentsOperation

    /** Shared virtual time of the test dispatchers and the refresh tracker. */
    @Inject
    lateinit var testScheduler: TestCoroutineScheduler

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Before
    fun setUp() {
        handler = { request -> respondPropfind(request) }
    }


    @Test
    fun testInvoke_whileRefreshing_setsLoading() = runTest(testScheduler) {
        val cursor = operation(root.id.toString(), null, null)
        awaitRefreshFinished()

        assertSoftly(cursor) {
            loading.shouldBeTrue()
            info.shouldBeNull()
            error.shouldBeNull()
        }
    }

    @Test
    fun testInvoke_propfindSucceeds_noError() = runTest(testScheduler) {
        val followUp = awaitRefreshFinished()

        assertSoftly(followUp) {
            error.shouldBeNull()
            count shouldBe 3
        }
    }

    @Test
    fun testInvoke_propfindFails_showsErrorInFollowUpQuery() = runTest(testScheduler) {
        handler = { respond("", HttpStatusCode.InternalServerError) }

        val followUp = awaitRefreshFinished()

        assertSoftly(followUp) {
            error shouldBe "HTTP 500 Internal Server Error"
            loading.shouldBeFalse()
            info.shouldBeNull()
        }
    }

    @Test
    fun testInvoke_secondQueryWithinCooldown_doesNotStartNewRefresh() = runTest(testScheduler) {
        awaitRefreshFinished()

        val second = operation(root.id.toString(), null, null)

        second.loading.shouldBeFalse()
        propfindCount() shouldBe 1
    }

    @Test
    fun testInvoke_afterError_secondQueryWithinCooldown_showsErrorWithoutNewRefresh() = runTest(testScheduler) {
        handler = { respond("", HttpStatusCode.InternalServerError) }
        awaitRefreshFinished()

        val second = operation(root.id.toString(), null, null)

        assertSoftly(second) {
            loading.shouldBeFalse()
            error shouldBe "HTTP 500 Internal Server Error"
        }
        propfindCount() shouldBe 1
    }

    @Test
    fun testInvoke_afterCooldown_startsNewRefresh() = runTest(testScheduler) {
        handler = { respond("", HttpStatusCode.InternalServerError) }
        awaitRefreshFinished()
        testScheduler.advanceTimeBy(FolderRefreshTracker.REFRESH_COOLDOWN)

        val next = operation(root.id.toString(), null, null)
        awaitRefreshFinished()

        assertSoftly(next) {
            loading.shouldBeTrue()
            error.shouldBeNull()
        }
        propfindCount() shouldBe 2
    }

    private fun propfindCount() =
        mockEngine.requestHistory.count { it.method.value.equals("PROPFIND", ignoreCase = true) }

    /** Queries [root], waits until all background refreshes are done and returns the follow-up query's cursor. */
    private suspend fun TestScope.awaitRefreshFinished(): DocumentsCursor {
        check(testScheduler === this@QueryChildDocumentsOperationTest.testScheduler) {
            "runTest must use the shared testScheduler, otherwise background refreshes never run"
        }
        operation(root.id.toString(), null, null)
        applicationScope.coroutineContext.job.children.toList().joinAll()
        return operation(root.id.toString(), null, null)
    }


    @Test
    fun testDoQueryChildren_insert() = runTest {
        // Query
        operation.queryChildren(root)

        // Assert new children were inserted into db
        documentDao.getChildren(root.id).map { it.displayName }
            .shouldContainExactly("Library", "MeowMeow_Cats.docx", "Secret_Document.pages")
    }

    @Test
    fun testDoQueryChildren_update() = runTest {
        // Create parent and root in database
        documentDao.get(root.id).shouldNotBeNull().displayName shouldBe "Test Mount"

        // Create a folder
        val folderId = documentDao.insert(
            WebDavDocument(mountId = root.mountId, parentId = root.id, name = "My_Books", isDirectory = true, displayName = "My Books")
        )
        assertSoftly(documentDao.get(folderId).shouldNotBeNull()) {
            name shouldBe "My_Books"
            displayName shouldBe "My Books"
        }

        // Query - should update the parent displayname and folder name
        operation.queryChildren(root)

        // Assert parent and children were updated in database
        documentDao.get(root.id).shouldNotBeNull().displayName shouldBe "Cats WebDAV"
        assertSoftly(documentDao.getChildren(root.id).first()) {
            name shouldBe "Library"
            displayName shouldBe "Library"
        }
    }

    @Test
    fun testDoQueryChildren_delete() = runTest {
        // Create a folder
        val folder = insertDocument(root, "deleteme", true)

        // Query - discovers serverside deletion
        operation.queryChildren(root)

        // Assert folder got deleted
        documentDao.get(folder.id).shouldBeNull()
    }

    @Test
    fun testDoQueryChildren_propfindFails_doesNotDeleteChildren() = runTest {
        // Create a child document in DB
        val child = insertDocument(root, "some_file.txt", false)
        handler = { respond("", HttpStatusCode.InternalServerError) }

        // Query - PROPFIND fails and propagates the error
        shouldThrow<HttpException> { operation.queryChildren(root) }

        // Child must NOT have been deleted despite the PROPFIND failure
        documentDao.get(child.id).shouldNotBeNull().name shouldBe "some_file.txt"
    }

    @Test
    fun testDoQueryChildren_updateTwoDirectoriesSimultaneously() = runTest {
        // Create two directories
        val parent1 = insertDocument(root, "parent1", true)
        val parent2 = insertDocument(root, "parent2", true)

        // Query - find children of two nodes simultaneously
        operation.queryChildren(parent1)
        operation.queryChildren(parent2)

        // Assert the two folders names have changed
        documentDao.getChildren(parent1.id).shouldBeSingle().name shouldBe "childOne.txt"
        documentDao.getChildren(parent2.id).shouldBeSingle().name shouldBe "childTwo.txt"
    }

    @Test
    fun testDoQueryChildren_folder_usesTrailingSlash() = runTest {
        val folder = insertDocument(root, "parent1", true)

        operation.queryChildren(folder)

        assertSoftly(mockEngine.requestHistory.shouldBeSingle()) {
            method.value shouldBe "PROPFIND"
            url.toString() shouldBe "https://mock.example.com/webdav/parent1/"
        }
    }

    @Test
    fun testDoQueryChildren_blankDisplayName_storedAsNull() = runTest {
        val parent = insertDocument(root, "parent3", true)

        operation.queryChildren(parent)

        assertSoftly(documentDao.getChildren(parent.id).shouldBeSingle()) {
            name shouldBe "blank.txt"
            displayName.shouldBeNull()
        }
    }

    @Test
    fun testDoQueryChildren_displayNameWithSurroundingWhitespace_trimmed() = runTest {
        val parent = insertDocument(root, "parent4", true)

        operation.queryChildren(parent)

        documentDao.getChildren(parent.id).shouldBeSingle().displayName shouldBe "Spaced"
    }


    // mock server

    private val xmlHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Xml.withCharset(Charsets.UTF_8).toString())

    /** Answers PROPFIND requests to the folder URLs (with trailing slash) below. */
    private fun MockRequestHandleScope.respondPropfind(request: HttpRequestData): HttpResponseData {
        val requestPath = request.url.encodedPath

        if (!request.method.value.equals("PROPFIND", ignoreCase = true))
            return respond("", HttpStatusCode.NotFound)

        val propsMap = mapOf(
            "/webdav/" to listOf(
                Resource("",
                    "<resourcetype><collection/></resourcetype>" +
                            "<displayname>Cats WebDAV</displayname>"
                ),
                Resource("Secret_Document.pages",
                    "<displayname>Secret_Document.pages</displayname>"
                ),
                Resource("MeowMeow_Cats.docx",
                    "<displayname>MeowMeow_Cats.docx</displayname>"
                ),
                Resource("Library",
                    "<resourcetype><collection/></resourcetype>" +
                            "<displayname>Library</displayname>"
                )
            ),
            "/webdav/parent1/" to listOf(
                Resource("childOne.txt", "<displayname>childOne.txt</displayname>")
            ),
            "/webdav/parent2/" to listOf(
                Resource("childTwo.txt", "<displayname>childTwo.txt</displayname>")
            ),
            "/webdav/parent3/" to listOf(
                Resource("blank.txt", "<displayname> </displayname>")
            ),
            "/webdav/parent4/" to listOf(
                Resource("spaced.txt", "<displayname> Spaced </displayname>")
            )
        )

        val resources = propsMap[requestPath]
            ?: return respond("", HttpStatusCode.NotFound)

        val responses = resources.joinToString("") { resource ->
            "<response><href>$requestPath${resource.name}</href>" +
                    "<propstat><prop>${resource.props}</prop></propstat></response>"
        }
        val multistatus =
            "<multistatus xmlns='DAV:' " +
                    "xmlns:CARD='urn:ietf:params:xml:ns:carddav' " +
                    "xmlns:CAL='urn:ietf:params:xml:ns:caldav'>" +
                    responses +
                    "</multistatus>"

        return respond(multistatus, HttpStatusCode.MultiStatus, xmlHeaders)
    }

    private data class Resource(val name: String, val props: String)

}
