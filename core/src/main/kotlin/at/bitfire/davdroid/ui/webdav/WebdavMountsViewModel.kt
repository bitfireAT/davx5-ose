/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.webdav

import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.db.WebDavMount
import at.bitfire.davdroid.webdav.DocumentProviderUtils
import at.bitfire.davdroid.webdav.WebDavMountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WebdavMountsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mountRepository: WebDavMountRepository
): ViewModel() {

    private val mounts = mountRepository.getAllFlow()

    // UI state
    val mountInfos = mountRepository.getAllWithRootFlow()
    var refreshingQuota by mutableStateOf(false)
        private set

    /** Whether the device has a file manager that can browse our document roots (independent of the mount). */
    // root ID doesn't matter for intent-filter matching, but the intent shape must match browseFiles()
    val canBrowseFiles = browseFilesIntent("").hasHandler()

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
        browseFilesIntent(mount.id.toString())

    private fun browseFilesIntent(rootId: String) = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(
            DocumentProviderUtils.buildRootUri(context, rootId),
            DocumentsContract.Root.MIME_TYPE_ITEM
        )
    }

    /** Returns whether there's an app that can handle this intent. */
    private fun Intent.hasHandler() = resolveActivity(context.packageManager) != null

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