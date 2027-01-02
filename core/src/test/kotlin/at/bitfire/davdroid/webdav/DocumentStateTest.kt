/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.ktor.http.HttpHeaders
import org.junit.Test
import java.time.Instant

class DocumentStateTest {

    @Test
    fun `conditionalHeaders() with ETag returns quoted If-Match header`() {
        val state = DocumentState(eTag = "etag")

        val headers = state.conditionalHeaders()

        headers[HttpHeaders.IfMatch] shouldBe "\"etag\""
        headers[HttpHeaders.IfUnmodifiedSince].shouldBeNull()
    }

    @Test
    fun `conditionalHeaders() with lastModified returns If-Unmodified-Since header`() {
        val state = DocumentState(lastModified = Instant.EPOCH)

        val headers = state.conditionalHeaders()

        headers[HttpHeaders.IfUnmodifiedSince] shouldBe "Thu, 01 Jan 1970 00:00:00 GMT"
        headers[HttpHeaders.IfMatch].shouldBeNull()
    }

    @Test
    fun `conditionalHeaders() with ETag and lastModified prefers If-Match`() {
        val state = DocumentState(eTag = "etag", lastModified = Instant.EPOCH)

        val headers = state.conditionalHeaders()

        headers[HttpHeaders.IfMatch] shouldBe "\"etag\""
        headers[HttpHeaders.IfUnmodifiedSince].shouldBeNull()
    }

    @Test
    fun `ofOrNull() with ETag returns state with ETag`() {
        val eTag = "etag"
        val lastModified: Instant? = null

        val result = DocumentState.ofOrNull(eTag = eTag, lastModified = lastModified)

        result shouldBe DocumentState(eTag = eTag)
    }

    @Test
    fun `ofOrNull() with lastModified returns state with lastModified`() {
        val eTag: String? = null
        val lastModified = Instant.EPOCH

        val result = DocumentState.ofOrNull(eTag = eTag, lastModified = lastModified)

        result shouldBe DocumentState(lastModified = lastModified)
    }

    @Test
    fun `ofOrNull() with ETag and lastModified returns state with both`() {
        val eTag = "etag"
        val lastModified = Instant.EPOCH

        val result = DocumentState.ofOrNull(eTag = eTag, lastModified = lastModified)

        result shouldBe DocumentState(eTag = eTag, lastModified = lastModified)
    }

    @Test
    fun `ofOrNull() without validators returns null`() {
        val eTag: String? = null
        val lastModified: Instant? = null

        val result = DocumentState.ofOrNull(eTag = eTag, lastModified = lastModified)

        result.shouldBeNull()
    }

}
