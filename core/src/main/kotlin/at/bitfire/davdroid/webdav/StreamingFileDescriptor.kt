/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import android.os.ParcelFileDescriptor
import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.dav4jvm.ktor.DavResource
import at.bitfire.dav4jvm.ktor.exception.HttpException
import at.bitfire.davdroid.util.DavUtils
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.content.ChannelWriterContent
import io.ktor.http.headersOf
import io.ktor.utils.io.copyTo
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.util.logging.Level
import java.util.logging.Logger
import javax.annotation.WillClose

/**
 * @param client    HTTP client to use (responsible for closing it)
 *
 * Either [download] or [upload] must be called to ensure that [client] is actually closed.
 */
class StreamingFileDescriptor @AssistedInject constructor(
    @Assisted @WillClose private val client: HttpClient,
    @Assisted private val url: Url,
    @Assisted private val mimeType: ContentType?,
    @Assisted private val externalScope: CoroutineScope,
    @Assisted private val finishedCallback: OnSuccessCallback,
    private val logger: Logger
) {

    @AssistedFactory
    interface Factory {
        fun create(
            client: HttpClient,
            url: Url,
            mimeType: ContentType?,
            externalScope: CoroutineScope,
            finishedCallback: OnSuccessCallback
        ): StreamingFileDescriptor
    }

    private val dav = DavResource(client, url)
    var transferred: Long = 0

    fun download() = doStreaming(false)
    fun upload() = doStreaming(true)

    private fun doStreaming(upload: Boolean): ParcelFileDescriptor {
        val (readFd, writeFd) = ParcelFileDescriptor.createReliablePipe()

        var success = false
        var documentState: DocumentState? = null
        var serverDate: Instant? = null
        externalScope.launch {
            try {
                if (upload)
                    uploadNow(readFd).let { (state, date) ->
                        documentState = state
                        serverDate = date
                    }
                else
                    downloadNow(writeFd)

                success = true
            } catch (e: HttpException) {
                logger.log(Level.WARNING, "HTTP error when opening remote file", e)
                writeFd.closeWithError("${e.statusCode} ${e.message}")
            } catch (e: Exception) {
                logger.log(Level.INFO, "Couldn't serve file (not necessarily an error)", e)
                writeFd.closeWithError(e.message)
            } finally {
                // close only our end; the other one belongs to the caller
                try {
                    if (upload)
                        readFd.close()
                    else
                        writeFd.close()
                } catch (_: IOException) {}

                client.close()
                finishedCallback.onFinished(transferred, documentState, serverDate, success)
            }
        }

        return if (upload)
            writeFd
        else
            readFd
    }

    /**
     * Downloads a WebDAV resource.
     *
     * @param writeFd   destination file descriptor (could for instance represent a local file)
     */
    private suspend fun downloadNow(writeFd: ParcelFileDescriptor) {
        dav.get(additionalHeaders = acceptHeaders()) { response ->
            ParcelFileDescriptor.AutoCloseOutputStream(writeFd).use { destination ->
                response.bodyAsChannel().toInputStream().use { source ->
                    transferred += source.copyTo(destination)
                }
                logger.fine("Downloaded $transferred byte(s) from $url")
            }
        }
    }

    /**
     * Uploads a WebDAV resource.
     *
     * @param readFd    source file descriptor (could for instance represent a local file)
     * @return          validators of the uploaded document (if any) and `Date` of the response (if any)
     */
    private suspend fun uploadNow(readFd: ParcelFileDescriptor): Pair<DocumentState?, Instant?> {
        val body = ChannelWriterContent(
            body = {
                if (!readFd.fileDescriptor.valid()) {
                    // AutoCloseInputStream will close the file descriptor after the first time the stream has been
                    // read. We'll throw here if a failed request is being retried, because we can't read from the
                    // source file descriptor a second time.
                    throw IOException("Source file descriptor is no longer valid. " +
                            "Possibly caused by a failed upload request being retried.")
                }
                ParcelFileDescriptor.AutoCloseInputStream(readFd).use { input ->
                    transferred = input.toByteReadChannel().copyTo(this)
                }
                logger.fine("Uploaded $transferred byte(s) to $url")
            },
            contentType = mimeType
        )
        return dav.put(body) { response ->
            Pair(
                DocumentState.fromHttpResponse(response),
                response.headers[HttpHeaders.Date]?.let { HttpUtils.parseDate(it) }
            )
        }
    }

    private fun acceptHeaders() = headersOf(HttpHeaders.Accept, DavUtils.acceptAnything(preferred = mimeType))


    fun interface OnSuccessCallback {
        /**
         * Called when the transfer has finished.
         *
         * @param transferred   number of transferred bytes
         * @param documentState validators of the uploaded document (null for downloads)
         * @param serverDate    `Date` of the upload response (null for downloads)
         * @param success       whether the transfer was successful
         */
        suspend fun onFinished(transferred: Long, documentState: DocumentState?, serverDate: Instant?, success: Boolean)
    }

}
