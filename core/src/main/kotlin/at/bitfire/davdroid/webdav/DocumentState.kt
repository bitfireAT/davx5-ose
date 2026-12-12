/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.dav4jvm.property.webdav.GetETag
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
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


    companion object {

        /**
         * Takes the validators from HTTP response headers. Weak ETags are ignored.
         *
         * @param response  HTTP response
         * @return state from `ETag` and `Last-Modified`, or null if the response has neither
         */
        fun fromHttpResponse(response: HttpResponse): DocumentState? {
            val eTag = GetETag.fromHttpResponse(response)?.takeIf { !it.weak }?.eTag
            val lastModified = response.headers[HttpHeaders.LastModified]?.let { HttpUtils.parseDate(it) }
            return if (eTag != null || lastModified != null)
                DocumentState(eTag, lastModified)
            else
                null
        }

    }

}
