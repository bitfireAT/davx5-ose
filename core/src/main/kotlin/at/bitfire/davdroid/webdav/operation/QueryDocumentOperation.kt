/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.content.Context
import android.database.Cursor
import android.provider.DocumentsContract.Document
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.webdav.DocumentProviderUtils
import at.bitfire.davdroid.webdav.DocumentsCursor
import at.bitfire.davdroid.webdav.thumbnail.ThumbnailProviderRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileNotFoundException
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

class QueryDocumentOperation @Inject constructor(
    @ApplicationContext private val context: Context,
    db: AppDatabase,
    private val logger: Logger,
    private val thumbnailProviderRegistry: ThumbnailProviderRegistry
) {

    private val documentDao = db.webDavDocumentDao()
    private val mountDao = db.webDavMountDao()

    /**
     * Queries a single document.
     *
     * @param documentId ID of the document
     * @param projection requested columns, or null for the default columns
     * @return cursor containing the document
     */
    suspend operator fun invoke(documentId: String, projection: Array<out String>?): Cursor {
        logger.log(Level.FINE, "WebDAV queryDocument {0} {1}", arrayOf(documentId, projection?.joinToString("+")))

        val doc = documentDao.get(documentId.toLong()) ?: throw FileNotFoundException()
        val parent = doc.parentId?.let { parentId ->
            documentDao.get(parentId)
        }

        return DocumentsCursor(projection ?: arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_FLAGS,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_ICON
        )).apply {
            val bundle = doc.toBundle(parent, thumbnailProviderRegistry.supportsAny(doc))
            logger.fine("queryDocument($documentId) = $bundle")

            // override display names of root documents
            if (parent == null) {
                val mount = mountDao.getById(doc.mountId)
                bundle.putString(Document.COLUMN_DISPLAY_NAME, mount.name)
            }

            addRow(bundle)

            // allow clients to observe changes of this document
            setNotificationUri(context.contentResolver, DocumentProviderUtils.documentUri(context, doc.id))
        }
    }

}
