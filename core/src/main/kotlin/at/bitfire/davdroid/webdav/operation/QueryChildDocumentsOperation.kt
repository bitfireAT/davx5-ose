/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.content.Context
import android.provider.DocumentsContract.Document
import at.bitfire.dav4jvm.ktor.DavCollection
import at.bitfire.dav4jvm.ktor.Response
import at.bitfire.dav4jvm.ktor.responsesWithRelation
import at.bitfire.dav4jvm.ktor.toContentTypeOrNull
import at.bitfire.dav4jvm.property.webdav.CurrentUserPrivilegeSet
import at.bitfire.dav4jvm.property.webdav.DisplayName
import at.bitfire.dav4jvm.property.webdav.GetContentLength
import at.bitfire.dav4jvm.property.webdav.GetContentType
import at.bitfire.dav4jvm.property.webdav.GetETag
import at.bitfire.dav4jvm.property.webdav.GetLastModified
import at.bitfire.dav4jvm.property.webdav.QuotaAvailableBytes
import at.bitfire.dav4jvm.property.webdav.QuotaUsedBytes
import at.bitfire.dav4jvm.property.webdav.ResourceType
import at.bitfire.dav4jvm.property.webdav.WebDAV
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.db.WebDavDocumentDao
import at.bitfire.davdroid.di.qualifier.ApplicationScope
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import at.bitfire.davdroid.webdav.DocumentProviderUtils
import at.bitfire.davdroid.webdav.DocumentSortByMapper
import at.bitfire.davdroid.webdav.DocumentsCursor
import at.bitfire.davdroid.webdav.FolderRefreshTracker
import at.bitfire.davdroid.webdav.thumbnail.ThumbnailProviderRegistry
import at.bitfire.synctools.util.trimToNull
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.FileNotFoundException
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

class QueryChildDocumentsOperation @Inject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    @ApplicationContext private val context: Context,
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    private val documentSortByMapper: Lazy<DocumentSortByMapper>,
    private val logger: Logger,
    private val refreshTracker: FolderRefreshTracker,
    private val thumbnailProviderRegistry: ThumbnailProviderRegistry
) {

    private val documentDao = db.webDavDocumentDao()

    /**
     * Queries cached children and refreshes them if needed.
     *
     * @param parentDocumentId ID of the parent document
     * @param projection       requested columns, or null for the default columns
     * @param sortOrder        SAF sort order, or null for the default order
     * @return cursor containing the cached children
     */
    suspend operator fun invoke(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): DocumentsCursor {
        logger.fine("WebDAV queryChildDocuments $parentDocumentId $projection $sortOrder")
        val parentId = parentDocumentId.toLong()
        val parent = documentDao.get(parentId) ?: throw FileNotFoundException()

        val columns = projection ?: arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_FLAGS,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED
        )

        // Register watcher
        val result = DocumentsCursor(columns)
        result.setNotificationUri(context.contentResolver, DocumentProviderUtils.childrenUri(context, parentId))

        // Dispatch worker querying for the children and keep track of it
        when (val state = refreshTracker.stateOrStartRefresh(parentId)) {
            null -> {       // state is now "running", start actual refresh
                applicationScope.launch {
                    val error = try {
                        queryChildren(parent)
                        null
                    } catch (e: Exception) {
                        logger.log(Level.WARNING, "Couldn't query children of $parent", e)
                        e.message ?: e.toString()
                    }
                    refreshTracker.finishRefresh(parentId, error)
                    // notify - effectively calling this method again
                    DocumentProviderUtils.notifyChanged(context, childrenOfIds = listOf(parentId))
                }
                result.loading = true
            }
            is FolderRefreshTracker.State.Running -> result.loading = true
            is FolderRefreshTracker.State.Finished -> state.error?.let { result.error = it }
        }

        // Prepare SORT BY clause
        val mapper = documentSortByMapper.get()
        val sqlSortBy = if (sortOrder != null)
            mapper.mapContentProviderToSql(sortOrder)
        else
            WebDavDocumentDao.DEFAULT_ORDER

        // Regardless of whether the worker is done, return the children we already have
        val children = documentDao.getChildren(parentId, sqlSortBy)
        for (child in children) {
            val bundle = child.toBundle(parent, supportsThumbnail = thumbnailProviderRegistry.supportsAny(child))
            result.addRow(bundle)
        }

        return result
    }

    /**
     * Finds children of given parent [WebDavDocument]. After querying, it
     * updates existing children, adds new ones or removes deleted ones.
     * Throws on failure; then the cached children are not deleted.
     *
     * Callers must ensure there is at most one running instance per [parent] (see [FolderRefreshTracker]).
     *
     * @param parent    folder to search for children
     */
    internal suspend fun queryChildren(parent: WebDavDocument) {
        val oldChildren = documentDao.getChildren(parent.id)
            .associateBy { it.name }
            .toMutableMap() // "name" of file/folder must be unique
        val newChildrenList = hashMapOf<String, WebDavDocument>()

        val parentUrl = parent.toKtorUrl(db)
        davClientBuilder.build(parent.mountId).use { client ->
            val folder = DavCollection(client, parentUrl)
            folder.propfind(1, *DAV_FILE_FIELDS)
                .responsesWithRelation()
                .collect { (response, relation) ->
                    logger.fine("$relation $response")

                    val resource: WebDavDocument =
                        when (relation) {
                            Response.HrefRelation.SELF ->       // it's about the parent
                                parent

                            Response.HrefRelation.MEMBER ->     // it's about a member
                                WebDavDocument(
                                    mountId = parent.mountId,
                                    parentId = parent.id,
                                    name = response.hrefName()
                                )

                            else -> {
                                // we didn't request this; log a warning and ignore it
                                logger.warning("Ignoring unexpected $response $relation in $parentUrl")
                                return@collect
                            }
                        }

                    val updatedResource = resource.copy(
                        isDirectory = response[ResourceType::class.java]?.types?.contains(WebDAV.Collection)
                            ?: resource.isDirectory,
                        displayName = response[DisplayName::class.java]?.displayName.trimToNull(),
                        mimeType = response[GetContentType::class.java]?.type?.toContentTypeOrNull(),
                        eTag = response[GetETag::class.java]?.takeIf { !it.weak }?.eTag,
                        lastModified = response[GetLastModified::class.java]?.lastModified?.toEpochMilli(),
                        size = response[GetContentLength::class.java]?.contentLength,
                        mayBind = response[CurrentUserPrivilegeSet::class.java]?.mayBind,
                        mayUnbind = response[CurrentUserPrivilegeSet::class.java]?.mayUnbind,
                        mayWriteContent = response[CurrentUserPrivilegeSet::class.java]?.mayWriteContent,
                        quotaAvailable = response[QuotaAvailableBytes::class.java]?.quotaAvailableBytes,
                        quotaUsed = response[QuotaUsedBytes::class.java]?.quotaUsedBytes
                    )

                    if (resource == parent)
                        documentDao.update(updatedResource)
                    else {
                        documentDao.insertOrUpdate(updatedResource)
                        newChildrenList[resource.name] = updatedResource
                    }

                    // remove resource from known child nodes, because not found on server
                    oldChildren.remove(resource.name)
                }
        }

        // Delete child nodes which were not rediscovered (deleted serverside)
        for ((_, oldChild) in oldChildren)
            documentDao.delete(oldChild)
    }


    companion object {

        val DAV_FILE_FIELDS = arrayOf(
            WebDAV.ResourceType,
            WebDAV.CurrentUserPrivilegeSet,
            WebDAV.DisplayName,
            WebDAV.GetETag,
            WebDAV.GetContentType,
            WebDAV.GetContentLength,
            WebDAV.GetLastModified,
            WebDAV.QuotaAvailableBytes,
            WebDAV.QuotaUsedBytes
        )

    }

}
