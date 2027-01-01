/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.webdav

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.db.WebDavMount
import at.bitfire.davdroid.ui.hasHandler
import at.bitfire.davdroid.util.broadcastReceiverFlow
import at.bitfire.davdroid.webdav.DocumentProviderUtils
import at.bitfire.davdroid.webdav.WebDavMountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ThumbnailNetworkStatus { UNRESTRICTED, METERED_REDUCED, DATA_SAVER_BLOCKED }

@HiltViewModel
class WebdavMountsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val connectivityManager: ConnectivityManager,
    private val mountRepository: WebDavMountRepository
): ViewModel() {

    private val mounts = mountRepository.getAllFlow()

    // UI state
    val mountInfos = mountRepository.getAllWithRootFlow()
    var refreshingQuota by mutableStateOf(false)
        private set

    /** Whether the device has a file manager that can browse our document roots (independent of the mount). */
    // root ID doesn't matter for intent-filter matching, but the intent shape must match browseFiles()
    val canBrowseFiles = browseFilesIntent(0).hasHandler(context)

    /** whether data saver is restricting background data ([ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED]) */
    private val dataSaverEnabled =
        broadcastReceiverFlow(
            context = context,
            filter = IntentFilter(ConnectivityManager.ACTION_RESTRICT_BACKGROUND_CHANGED),
            immediate = true
        ).map {
            connectivityManager.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        }

    /** whether the active network is metered */
    private val activeNetworkMetered = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
            }
        }
        connectivityManager.registerDefaultNetworkCallback(callback)
        // initial value, also emitted when there's no default network (callback never fires then)
        trySend(connectivityManager.isActiveNetworkMetered)
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    val thumbnailNetworkStatus: StateFlow<ThumbnailNetworkStatus> = combine(
        dataSaverEnabled,
        activeNetworkMetered
    ) { dataSaverEnabled, isMetered ->
        when {
            isMetered && dataSaverEnabled -> ThumbnailNetworkStatus.DATA_SAVER_BLOCKED
            isMetered -> ThumbnailNetworkStatus.METERED_REDUCED
            else -> ThumbnailNetworkStatus.UNRESTRICTED
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThumbnailNetworkStatus.UNRESTRICTED)

    init {
        // refresh quota as soon as mounts are available
        viewModelScope.launch {
            mounts.collect {
                refreshQuota()
            }
        }
    }

    /**
     * Returns an intent to browse [mount] in the system file manager.
     */
    fun browseFiles(mount: WebDavMount) =
        browseFilesIntent(mount.id)

    private fun browseFilesIntent(rootId: Long) = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(
            DocumentProviderUtils.rootUri(context, rootId),
            DocumentsContract.Root.MIME_TYPE_ITEM
        )
    }

    /**
     * Refreshes quota of all mounts (causes progress bar to be shown during refresh).
     */
    fun refreshQuota() {
        if (refreshingQuota)
            return
        refreshingQuota = true

        viewModelScope.launch {
            mountRepository.refreshAllQuota()
            refreshingQuota = false
        }
    }

    /**
     * Removes the mountpoint locally (= deletes connection information).
     */
    fun remove(mount: WebDavMount) {
        viewModelScope.launch {
            mountRepository.delete(mount)
        }
    }

}