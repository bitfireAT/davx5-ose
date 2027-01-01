/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

/** How network conditions restrict thumbnail generation. */
enum class ThumbnailNetworkPolicy {

    /** no restrictions, full thumbnails */
    UNRESTRICTED,

    /** on a metered connection → reduce traffic, only extract cheap thumbnails */
    METERED_REDUCED,

    /** data saver is active and shall be applied → don't fetch files just for thumbnails */
    DATA_SAVER_BLOCKED;

    companion object {
        /**
         * Maps network conditions to the thumbnail restriction status. Data saver only applies on
         * metered networks.
         *
         * @param isMetered       whether the active network is metered
         * @param dataSaverActive whether data saver is active, i.e. restrictBackgroundStatus is
         *                        ENABLED or WHITELISTED (not DISABLED)
         * @return [DATA_SAVER_BLOCKED] if metered and data saver active, [METERED_REDUCED] if metered
         *         without data saver, [UNRESTRICTED] if unmetered
         */
        fun of(isMetered: Boolean, dataSaverActive: Boolean): ThumbnailNetworkPolicy = when {
            isMetered && dataSaverActive -> DATA_SAVER_BLOCKED
            isMetered -> METERED_REDUCED
            else -> UNRESTRICTED
        }
    }

}
