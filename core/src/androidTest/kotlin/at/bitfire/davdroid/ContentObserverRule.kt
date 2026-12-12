/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid

import android.content.ContentResolver
import android.database.ContentObserver
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import at.bitfire.davdroid.TestUtils.eventuallyRealTime
import io.kotest.matchers.collections.shouldContainAll
import org.junit.rules.ExternalResource
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Records all content change notifications of [authority] during a test.
 *
 * @param authority content authority to observe (including all its URIs)
 */
class ContentObserverRule(private val authority: String) : ExternalResource() {

    private val resolver by lazy { InstrumentationRegistry.getInstrumentation().targetContext.contentResolver }

    private val notifiedUris = ConcurrentLinkedQueue<Uri>()

    private val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (uri != null)
                notifiedUris += uri
        }
    }

    override fun before() {
        val authorityUri = Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(authority).build()
        resolver.registerContentObserver(authorityUri, true, observer)
    }

    override fun after() {
        resolver.unregisterContentObserver(observer)
    }

    /**
     * Waits until all [uris] have been notified, in real time (not the virtual time of runTest).
     *
     * @param uris URIs that are expected to be notified (exactly, not their descendants)
     */
    suspend fun shouldHaveNotified(vararg uris: Uri) {
        eventuallyRealTime {
            notifiedUris.toList() shouldContainAll uris.toList()
        }
    }

}
