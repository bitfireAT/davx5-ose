/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Point
import at.bitfire.davdroid.db.WebDavDocument

/**
 * A way to obtain thumbnails of WebDAV documents. Caching is up to the caller.
 */
interface ThumbnailProvider {

    /**
     * Obtains a thumbnail.
     *
     * @param doc       document to get the thumbnail for
     * @param sizeHint  preferred size (the thumbnail may be smaller or larger)
     * @return encoded image, or null if this provider has none
     */
    suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray?

}
