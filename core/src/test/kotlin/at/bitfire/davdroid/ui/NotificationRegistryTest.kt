/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui

import android.Manifest.permission.POST_NOTIFICATIONS
import androidx.core.app.NotificationCompat
import io.kotest.matchers.shouldNotBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.logging.Logger

@RunWith(RobolectricTestRunner::class)
class NotificationRegistryTest {

    private val context = RuntimeEnvironment.getApplication()
    private val registry = NotificationRegistry(context, Logger.getGlobal())

    @Test
    fun `notifyIfPossible() passes different request codes for adjacent IDs with correspondingly shifted tags`() {
        shadowOf(context).grantPermissions(POST_NOTIFICATIONS)
        val requestCodes = mutableListOf<Int>()

        for ((id, tag) in listOf(10 to "collection-21", 11 to "collection-11"))
            registry.notifyIfPossible(id, tag) { requestCode ->
                requestCodes += requestCode
                NotificationCompat.Builder(context, registry.CHANNEL_GENERAL).build()
            }

        requestCodes[0] shouldNotBe requestCodes[1]
    }

}
