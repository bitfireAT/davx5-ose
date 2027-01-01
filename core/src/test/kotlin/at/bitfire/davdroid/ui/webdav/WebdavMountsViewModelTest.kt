/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.webdav

import android.net.ConnectivityManager
import android.net.NetworkInfo
import at.bitfire.davdroid.webdav.WebDavMountRepository
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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
    fun `thumbnailNetworkStatus is UNRESTRICTED on unmetered network without data saver`() = runTest(testDispatcher) {
        setActiveNetwork(metered = false)
        shadowConnectivityManager.setRestrictBackgroundStatus(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED)
        val repository = mockk<WebDavMountRepository>(relaxed = true)

        val viewModel = WebdavMountsViewModel(context, connectivityManager, repository)
        advanceUntilIdle()

        viewModel.thumbnailNetworkStatus.value shouldBe ThumbnailNetworkStatus.UNRESTRICTED
    }

    @Test
    fun `thumbnailNetworkStatus is METERED_REDUCED on metered network without data saver`() = runTest(testDispatcher) {
        setActiveNetwork(metered = true)
        shadowConnectivityManager.setRestrictBackgroundStatus(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED)
        val repository = mockk<WebDavMountRepository>(relaxed = true)

        val viewModel = WebdavMountsViewModel(context, connectivityManager, repository)
        advanceUntilIdle()

        viewModel.thumbnailNetworkStatus.value shouldBe ThumbnailNetworkStatus.METERED_REDUCED
    }

    @Test
    fun `thumbnailNetworkStatus is DATA_SAVER_BLOCKED on metered network with data saver`() = runTest(testDispatcher) {
        setActiveNetwork(metered = true)
        shadowConnectivityManager.setRestrictBackgroundStatus(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED)
        val repository = mockk<WebDavMountRepository>(relaxed = true)

        val viewModel = WebdavMountsViewModel(context, connectivityManager, repository)
        advanceUntilIdle()

        viewModel.thumbnailNetworkStatus.value shouldBe ThumbnailNetworkStatus.DATA_SAVER_BLOCKED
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
