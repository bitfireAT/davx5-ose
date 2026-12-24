/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test
import java.io.ByteArrayInputStream

@OptIn(UnstableApi::class)
class BufferedDataSourceTest {

    private val upstream = mockk<DataSource>(relaxed = true)
    private val source = BufferedDataSource(upstream)


    @Test
    fun `open() discards data of previous request`() {
        serve(byteArrayOf(1, 2, 3))
        source.open(mockk())
        source.readByte()
        serve(byteArrayOf(4, 5, 6))

        source.open(mockk())

        source.readByte() shouldBe 4
    }

    @Test
    fun `read() combines small reads`() {
        serve(byteArrayOf(1, 2, 3))
        source.open(mockk())

        val bytes = List(3) { source.readByte() }

        bytes shouldBe listOf<Byte>(1, 2, 3)
        verify(exactly = 1) { upstream.read(any(), any(), any()) }
    }

    @Test
    fun `read() returns END_OF_INPUT at end of data`() {
        serve(byteArrayOf())
        source.open(mockk())

        val result = source.read(ByteArray(1), 0, 1)

        result shouldBe C.RESULT_END_OF_INPUT
    }

    @Test
    fun `getResponseHeaders() returns headers of original source`() {
        val headers = mapOf("ETag" to listOf("\"etag\""))
        every { upstream.responseHeaders } returns headers

        val result = source.responseHeaders

        result shouldBe headers
    }


    // helpers

    private fun serve(data: ByteArray) {
        val stream = ByteArrayInputStream(data)
        every { upstream.open(any<DataSpec>()) } returns data.size.toLong()
        every { upstream.read(any(), any(), any()) } answers {
            stream.read(firstArg(), secondArg(), thirdArg())
        }
    }

    private fun DataSource.readByte(): Byte {
        val buffer = ByteArray(1)
        read(buffer, 0, 1)
        return buffer[0]
    }

}
