/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.util

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ProviderInfo
import android.content.pm.ResolveInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PackageManagerUtilsTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `hasHandler() returns false when no app can handle the intent`() {
        val intent = Intent("at.bitfire.davdroid.test.UNKNOWN_ACTION")

        assertFalse(intent.hasHandler(context))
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
    fun `hasProvider() returns false when the provider is unknown`() {
        assertFalse(context.packageManager.hasProvider("at.bitfire.davdroid.test.unknown_authority"))
    }

    @Test
    fun `hasProvider() returns true when the provider exists`() {
        shadowOf(context.packageManager).addOrUpdateProvider(ProviderInfo().apply {
            authority = "at.bitfire.davdroid.test.provider"
            packageName = context.packageName
            name = "TestProvider"
        })

        assertTrue(context.packageManager.hasProvider("at.bitfire.davdroid.test.provider"))
    }

}
