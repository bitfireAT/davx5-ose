/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import at.bitfire.davdroid.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
class ActivityUtilsTest {

    private val context = RuntimeEnvironment.getApplication()
    private val unknownIntent = Intent("at.bitfire.davdroid.test.UNKNOWN_ACTION").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @Before
    fun setUp() {
        shadowOf(context).checkActivities(true)
    }


    @Test
    fun `showActivityNotFoundToast() shows the activity_not_found toast`() {
        ActivityUtils.showActivityNotFoundToast(context)

        assertEquals(context.getString(R.string.activity_not_found), ShadowToast.getTextOfLatestToast())
    }


    @Test
    fun `hasHandler() returns false when no app can handle the intent`() {
        assertFalse(unknownIntent.hasHandler(context))
    }

    @Test
    fun `hasHandler() returns true when an app can handle the intent`() {
        val intent = Intent(Intent.ACTION_VIEW)
        shadowOf(context.packageManager).addResolveInfoForIntent(intent, ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = context.packageName
                name = "TestActivity"
            }
        })

        assertTrue(intent.hasHandler(context))
    }


    @Test
    fun `tryStartActivity() starts the activity when an app can handle the intent`() {
        val intent = Intent(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        shadowOf(context.packageManager).addResolveInfoForIntent(intent, ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = context.packageName
                name = "TestActivity"
            }
        })

        context.tryStartActivity(intent, onError = { fail() })

        assertEquals(intent, shadowOf(context).nextStartedActivity)
    }

    @Test
    fun `tryStartActivity() calls onError when no app can handle the intent`() {
        var error = false

        context.tryStartActivity(unknownIntent, onError = { error = true })

        assertTrue(error)
    }

    @Test
    fun `tryStartActivity() shows a toast by default when no app can handle the intent`() {
        context.tryStartActivity(unknownIntent)

        assertEquals(context.getString(R.string.activity_not_found), ShadowToast.getTextOfLatestToast())
    }


    @Test
    fun `tryLaunch() calls onError when launch() throws ActivityNotFoundException`() {
        val launcher = TestLauncher { throw ActivityNotFoundException() }
        var error = false

        launcher.tryLaunch("input", onError = { error = true })

        assertTrue(error)
    }

    @Test
    fun `tryLaunch() doesn't call onError when launch() succeeds`() {
        var launchedInput: String? = null
        val launcher = TestLauncher { launchedInput = it }
        var error = false

        launcher.tryLaunch("input", onError = { error = true })

        assertEquals("input", launchedInput)
        assertFalse(error)
    }


    private class TestLauncher(
        private val onLaunch: (String) -> Unit
    ) : ActivityResultLauncher<String>() {
        override val contract: ActivityResultContract<String, *> = ActivityResultContracts.GetContent()
        override fun launch(input: String, options: ActivityOptionsCompat?) = onLaunch(input)
        override fun unregister() {}
    }

}
