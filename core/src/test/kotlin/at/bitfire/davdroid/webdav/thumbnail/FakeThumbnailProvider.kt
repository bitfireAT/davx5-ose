/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Point
import at.bitfire.davdroid.db.WebDavDocument
import io.ktor.http.ContentType

internal class FakeThumbnailProvider(
    override val supportedFileExtensions: Set<String> = emptySet(),
    override val supportedMimeTypes: Set<ContentType> = emptySet()
) : ThumbnailProvider {

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? = null

}

internal fun thumbnailDocument(name: String, mimeType: ContentType?) = WebDavDocument(
    mountId = 1,
    parentId = null,
    name = name,
    mimeType = mimeType
)
