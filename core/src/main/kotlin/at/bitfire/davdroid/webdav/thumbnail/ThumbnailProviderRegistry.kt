/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import at.bitfire.davdroid.db.WebDavDocument
import javax.inject.Inject

/** Ordered thumbnail providers and their document capabilities. */
class ThumbnailProviderRegistry internal constructor(
    internal val providers: List<ThumbnailProvider>
) {

    @Inject
    constructor(
        embeddedThumbnailProvider: EmbeddedThumbnailProvider,
        rescaleThumbnailProvider: RescaleThumbnailProvider,
        videoThumbnailProvider: VideoThumbnailProvider
    ) : this(
        listOf(
            // images
            embeddedThumbnailProvider,  // try embedded thumbnail first
            rescaleThumbnailProvider,   // fall back to full rescale
            // videos
            videoThumbnailProvider
        )
    )

    /**
     * Checks whether any registered provider declares support for a document.
     *
     * @param doc document to check
     * @return whether at least one provider supports the document
     */
    fun supportsAny(doc: WebDavDocument): Boolean = providers.any { provider ->
        provider.supports(doc)
    }

}
