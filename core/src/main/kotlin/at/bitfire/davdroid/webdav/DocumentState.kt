/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.dav4jvm.QuotedStringUtils
import at.bitfire.dav4jvm.property.webdav.GetETag
import io.ktor.client.statement.HttpResponse
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import java.time.Instant

data class DocumentState(
    val eTag: String? = null,
    val lastModified: Instant? = null
) {

    init {
        if (eTag == null && lastModified == null)
            throw IllegalArgumentException("Either ETag or Last-Modified is required")
    }

    override fun toString() =
        if (eTag != null)
            "eTag=$eTag"
        else
            "lastModified=$lastModified"

    /** `If-Match` or `If-Unmodified-Since` header that fails the request with 412 if the document changed. */
    fun conditionalHeaders(): Headers =
        eTag?.let { eTag ->
            headersOf(HttpHeaders.IfMatch, QuotedStringUtils.asQuotedString(eTag))
        } ?: lastModified?.let { lastModified ->
            headersOf(HttpHeaders.IfUnmodifiedSince, HttpUtils.formatDate(lastModified))
        } ?: Headers.Empty


    companion object {

        /**
         * Creates a state from the given validators.
         *
         * @param eTag         ETag, or null if unknown
         * @param lastModified last modification date, or null if unknown
         * @return state with the given validators, or null if both are null
         */
        fun ofOrNull(eTag: String?, lastModified: Instant?): DocumentState? =
            if (eTag != null || lastModified != null)
                DocumentState(eTag, lastModified)
            else
                null

        /**
         * Takes the validators from HTTP response headers. Weak ETags are ignored.
         *
         * @param response  HTTP response
         * @return state from `ETag` and `Last-Modified`, or null if the response has neither
         */
        fun fromHttpResponse(response: HttpResponse): DocumentState? {
            val eTag = GetETag.fromHttpResponse(response)?.takeIf { !it.weak }?.eTag
            val lastModified = response.headers[HttpHeaders.LastModified]?.let { HttpUtils.parseDate(it) }
            return ofOrNull(eTag = eTag, lastModified = lastModified)
        }

    }

}
