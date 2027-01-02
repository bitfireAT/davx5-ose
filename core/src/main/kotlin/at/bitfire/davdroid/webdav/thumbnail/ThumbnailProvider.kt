/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Point
import at.bitfire.davdroid.db.WebDavDocument
import io.ktor.http.ContentType

/**
 * A way to obtain thumbnails of WebDAV documents. Caching is up to the caller.
 */
interface ThumbnailProvider {

    /** Filename suffixes, including the leading dot, that this provider declares as supported. */
    val supportedFileExtensions: Set<String>
        get() = emptySet()

    /** MIME types that this provider declares as supported. */
    val supportedMimeTypes: Set<ContentType>
        get() = emptySet()

    /** Whether this provider may only be used on unmetered networks. */
    val requiresUnmeteredNetwork: Boolean
        get() = false

    /**
     * Informative metadata check; direct [getThumbnail] calls may attempt any document.
     *
     * @param doc       document to check
     * @return whether the file extension or MIME type is declared as supported
     */
    fun supports(doc: WebDavDocument): Boolean =
        supportedFileExtensions.any { extension ->
            doc.name.endsWith(extension, ignoreCase = true)
        } || supportedMimeTypes.any { supported ->
            doc.mimeType?.match(supported) == true
        }

    /**
     * Obtains a thumbnail.
     *
     * @param doc       document to get the thumbnail for
     * @param sizeHint  preferred size (the thumbnail may be smaller or larger)
     * @return encoded image, or null if this provider has none
     */
    suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray?

}
