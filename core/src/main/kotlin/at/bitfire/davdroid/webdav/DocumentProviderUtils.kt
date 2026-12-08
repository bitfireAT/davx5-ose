/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract.buildChildDocumentsUri
import android.provider.DocumentsContract.buildDocumentUri
import android.provider.DocumentsContract.buildRootUri
import android.provider.DocumentsContract.buildRootsUri
import android.webkit.MimeTypeMap
import at.bitfire.davdroid.R
import java.util.logging.Logger

object DocumentProviderUtils {

    const val MAX_DISPLAYNAME_TO_MEMBERNAME_ATTEMPTS = 5

    private val logger
        get() = Logger.getLogger(javaClass.name)

    internal fun displayNameToMemberName(displayName: String, appendNumber: Int = 0): String {
        val safeName = displayName.filterNot { it.isISOControl() }

        if (appendNumber != 0) {
            val extension: String? = MimeTypeMap.getFileExtensionFromUrl(displayName)
            if (extension != null) {
                val baseName = safeName.removeSuffix(".$extension")
                return "${baseName}_$appendNumber.$extension"
            } else
                return "${safeName}_$appendNumber"
        } else
            return safeName
    }

    /**
     * URI of a document of our document provider.
     *
     * @param context context to get the authority from
     * @param documentId ID of the document
     * @return document URI
     */
    internal fun documentUri(context: Context, documentId: Long): Uri =
        buildDocumentUri(context.getString(R.string.webdav_authority), documentId.toString())

    /**
     * URI of the children listing of a folder of our document provider.
     *
     * @param context context to get the authority from
     * @param parentDocumentId ID of the folder
     * @return children URI
     */
    internal fun childrenUri(context: Context, parentDocumentId: Long): Uri =
        buildChildDocumentsUri(context.getString(R.string.webdav_authority), parentDocumentId.toString())

    /**
     * Notifies observers of changed documents and folder listings.
     *
     * @param context context to get the content resolver from
     * @param documentIds IDs of changed documents
     * @param childrenOfIds IDs of folders whose listings changed (`null` is ignored, e.g. the parent of a root)
     */
    internal fun notifyChanged(
        context: Context,
        documentIds: Collection<Long> = emptyList(),
        childrenOfIds: Collection<Long?> = emptyList()
    ) {
        val uris = documentIds.map { documentUri(context, it) } +
                childrenOfIds.filterNotNull().map { childrenUri(context, it) }
        logger.fine("Notifying observers of $uris")

        val resolver = context.contentResolver
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                resolver.notifyChange(uris, null, 0)
            else ->
                for (uri in uris)
                    resolver.notifyChange(uri, null)
        }
    }

    /** URI of the root document of [rootId] of our document provider. */
    internal fun rootUri(context: Context, rootId: String) =
        buildRootUri(context.getString(R.string.webdav_authority), rootId)

    internal fun notifyMountsChanged(context: Context) {
        context.contentResolver.notifyChange(
            buildRootsUri(context.getString(R.string.webdav_authority)),
            null)
    }

}
