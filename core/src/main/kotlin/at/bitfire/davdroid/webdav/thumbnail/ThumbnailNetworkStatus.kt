/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

/** How network conditions restrict thumbnail generation. */
enum class ThumbnailNetworkStatus {

    UNRESTRICTED, METERED_REDUCED, DATA_SAVER_BLOCKED;

    companion object {
        fun of(isMetered: Boolean, dataSaverEnabled: Boolean): ThumbnailNetworkStatus = when {
            isMetered && dataSaverEnabled -> DATA_SAVER_BLOCKED
            isMetered -> METERED_REDUCED
            else -> UNRESTRICTED
        }
    }

}
