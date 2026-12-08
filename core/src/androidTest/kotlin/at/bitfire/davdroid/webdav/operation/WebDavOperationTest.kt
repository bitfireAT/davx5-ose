/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.provider.DocumentsContract
import at.bitfire.davdroid.R
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.db.WebDavMount
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Rule
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Base for WebDAV operation tests: mount at `https://mock.example.com/webdav/` and a [mockEngine] answering with [handler].
 * Subclasses need `@BindValue @JvmField val httpClientBuilder = mockHttpClientBuilder()` (Hilt allows `@BindValue` only there).
 */
abstract class WebDavOperationTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var db: AppDatabase

    /** Answers requests to [mockEngine]; defaults to 201 Created. */
    var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = {
        respond("", HttpStatusCode.Created)
    }

    val mockEngine = MockEngine { request -> handler(request) }

    val documentDao by lazy { db.webDavDocumentDao() }

    lateinit var root: WebDavDocument

    private val observers = mutableListOf<ContentObserver>()

    @Before
    fun setUpWebDav() {
        hiltRule.inject()

        runBlocking {
            val mountDao = db.webDavMountDao()
            val mountId = mountDao.insert(WebDavMount(name = "Test Mount", url = Url("https://mock.example.com/webdav/")))
            root = documentDao.getOrCreateRoot(mountDao.getById(mountId))
        }
    }

    @After
    fun unregisterObservers() {
        observers.forEach { context.contentResolver.unregisterContentObserver(it) }
    }

    fun mockHttpClientBuilder(): DavHttpClientBuilder = mockk {
        coEvery { build(any(), any()) } answers { HttpClient(mockEngine) }
    }

    suspend fun insertDocument(parent: WebDavDocument, name: String, isDirectory: Boolean, displayName: String? = null): WebDavDocument {
        val id = documentDao.insert(
            WebDavDocument(mountId = parent.mountId, parentId = parent.id, name = name, isDirectory = isDirectory, displayName = displayName)
        )
        return documentDao.get(id)!!
    }

    fun documentUri(doc: WebDavDocument): Uri =
        DocumentsContract.buildDocumentUri(context.getString(R.string.webdav_authority), doc.id.toString())

    /**
     * Observes [uri] (without descendants).
     *
     * @param uri URI to observe
     * @return completed on the first change notification
     */
    fun observeChange(uri: Uri): CompletableDeferred<Unit> {
        val changed = CompletableDeferred<Unit>()
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                changed.complete(Unit)
            }
        }
        context.contentResolver.registerContentObserver(uri, false, observer)
        observers += observer
        return changed
    }

    /** Waits in real time (not the virtual time of runTest) until the notification has arrived. */
    suspend fun CompletableDeferred<Unit>.shouldComplete() =
        withContext(Dispatchers.IO) {
            eventually(5.seconds) {
                withClue("change notification") { isCompleted.shouldBeTrue() }
            }
        }

}
