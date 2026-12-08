/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import at.bitfire.dav4jvm.ktor.toContentTypeOrNull
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import at.bitfire.davdroid.webdav.DocumentProviderUtils
import at.bitfire.davdroid.webdav.HeadResponse
import at.bitfire.davdroid.webdav.RandomAccessCallbackWrapper
import at.bitfire.davdroid.webdav.StreamingFileDescriptor
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import java.io.FileNotFoundException
import java.util.logging.Logger
import javax.annotation.WillNotClose
import javax.inject.Inject

class OpenDocumentOperation @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val davClientBuilder: DavHttpClientBuilder,
    private val logger: Logger,
    private val randomAccessCallbackWrapperFactory: RandomAccessCallbackWrapper.Factory,
    private val streamingFileDescriptorFactory: StreamingFileDescriptor.Factory
) {

    private val documentDao = db.webDavDocumentDao()

    suspend operator fun invoke(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        logger.fine("WebDAV openDocument $documentId $mode $signal")

        val doc = documentDao.get(documentId.toLong()) ?: throw FileNotFoundException()
        val url = doc.toKtorUrl(db)
        val client = davClientBuilder.build(doc.mountId, logBody = false)

        val readOnlyMode = when (mode) {
            "r" -> true
            "w", "wt" -> false
            else -> throw UnsupportedOperationException("Mode $mode not supported by WebDAV")
        }

        val accessScope = CoroutineScope(SupervisorJob())
        signal?.setOnCancelListener {
            logger.fine("Cancelling WebDAV access to $url")
            accessScope.cancel()
        }

        val fileInfo = accessScope.async {
            headRequest(client, url)
        }.await()
        logger.fine("Received file info: $fileInfo")

        val contentType = doc.mimeType?.toString().toContentTypeOrNull()

        // RandomAccessCallback.Wrapper / StreamingFileDescriptor are responsible for closing httpClient
        return if (
            androidSupportsRandomAccess &&
            readOnlyMode &&                     // WebDAV doesn't support random write access (natively)
            fileInfo.size != null &&            // file descriptor must return a useful value on getFileSize()
            (fileInfo.eTag != null || fileInfo.lastModified != null) &&     // we need a method to determine when the document changes during access
            fileInfo.supportsPartial == true    // WebDAV server must advertise random access
        ) {
            logger.fine("Creating RandomAccessCallback for $url")
            val accessor = randomAccessCallbackWrapperFactory.create(client, url, contentType, fileInfo, accessScope)
            accessor.fileDescriptor()

        } else {
            logger.fine("Creating StreamingFileDescriptor for $url")
            val fd = streamingFileDescriptorFactory.create(
                client = client,
                url = url,
                mimeType = contentType,
                externalScope = accessScope
            ) { transferred, uploadResult, success ->
                // called when transfer is finished
                if (!success)
                    return@create

                if (!readOnlyMode /* write access */) {
                    documentDao.update(
                        doc.copy(
                            size = transferred,
                            // the previous ETag is stale after a write, so it can't be kept
                            eTag = uploadResult?.documentState?.eTag,
                            // Date isn't a validator, but still better than the client clock
                            lastModified = (uploadResult?.documentState?.lastModified ?: uploadResult?.serverDate)?.toEpochMilli()
                                ?: System.currentTimeMillis()
                        )
                    )
                }

                DocumentProviderUtils.notifyChanged(
                    context,
                    documentIds = if (readOnlyMode) emptyList() else listOf(doc.id),
                    childrenOfIds = listOf(doc.parentId)
                )
            }

            if (readOnlyMode)
                fd.download()
            else
                fd.upload()
        }
    }

    private suspend fun headRequest(@WillNotClose client: HttpClient, url: Url): HeadResponse =
        HeadResponse.fromUrl(client, url)


    companion object {

        /** openProxyFileDescriptor (required for random access) exists since Android 8.0 */
        val androidSupportsRandomAccess = Build.VERSION.SDK_INT >= 26

    }

}
