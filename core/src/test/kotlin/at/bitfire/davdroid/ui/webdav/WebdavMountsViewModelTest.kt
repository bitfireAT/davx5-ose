/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.webdav

import android.net.ConnectivityManager
import android.net.NetworkInfo
import at.bitfire.davdroid.webdav.WebDavMountRepository
import at.bitfire.davdroid.webdav.thumbnail.ThumbnailNetworkPolicy
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkInfo

// wiring test: catches swapped combine arguments (both Boolean); the mapping itself is tested in ThumbnailNetworkPolicyTest
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class WebdavMountsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val context = RuntimeEnvironment.getApplication()
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val shadowConnectivityManager = shadowOf(connectivityManager)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `thumbnailNetworkPolicy is METERED_REDUCED on metered network without data saver`() = runTest(testDispatcher) {
        statusFor(metered = true, restrictBackgroundStatus = ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED) shouldBe ThumbnailNetworkPolicy.METERED_REDUCED
    }

    @Test
    fun `thumbnailNetworkPolicy is UNRESTRICTED on unmetered network with data saver`() = runTest(testDispatcher) {
        statusFor(metered = false, restrictBackgroundStatus = ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) shouldBe ThumbnailNetworkPolicy.UNRESTRICTED
    }

    @Test
    fun `thumbnailNetworkPolicy is DATA_SAVER_BLOCKED on metered network when data saver whitelists the app`() = runTest(testDispatcher) {
        statusFor(metered = true, restrictBackgroundStatus = ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED) shouldBe ThumbnailNetworkPolicy.DATA_SAVER_BLOCKED
    }

    private suspend fun TestScope.statusFor(metered: Boolean, restrictBackgroundStatus: Int): ThumbnailNetworkPolicy {
        setActiveNetwork(metered)
        shadowConnectivityManager.setRestrictBackgroundStatus(restrictBackgroundStatus)
        val viewModel = WebdavMountsViewModel(context, connectivityManager, mockk<WebDavMountRepository>(relaxed = true))
        backgroundScope.launch { viewModel.thumbnailNetworkPolicy.collect { } }
        advanceUntilIdle()
        return viewModel.thumbnailNetworkPolicy.value
    }

    @Suppress("DEPRECATION") // Robolectric's shadow only supports NetworkInfo-based network control
    private fun setActiveNetwork(metered: Boolean) {
        shadowConnectivityManager.setActiveNetworkInfo(
            ShadowNetworkInfo.newInstance(
                /* detailedState = */ NetworkInfo.DetailedState.CONNECTED,
                /* type = */ if (metered) ConnectivityManager.TYPE_MOBILE else ConnectivityManager.TYPE_WIFI,
                /* subType = */ 0,
                /* isAvailable = */ true,
                /* state = */ NetworkInfo.State.CONNECTED
            )
        )
    }

}
