/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.davdroid.db.WebDavDocument
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import java.time.Instant

/**
 * Creates headers that make a request fail with 412 if the document has changed on the server.
 *
 * @return `If-Match` or `If-Unmodified-Since` header; empty if neither ETag nor modification date is known
 */
internal fun WebDavDocument.conditionalHeaders(): Headers = Headers.build {
    eTag?.let { eTag ->
        append(HttpHeaders.IfMatch, "\"$eTag\"")
    } ?: lastModified?.let { lastModified ->
        append(HttpHeaders.IfUnmodifiedSince, HttpUtils.formatDate(Instant.ofEpochMilli(lastModified)))
    }
}
