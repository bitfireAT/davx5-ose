/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.BufferedInputStream
import java.io.InputStream

/**
 * Reads ahead, because Media3 reads the index of MKV files in millions of tiny steps, which are slow with Ktor.
 *
 * @param upstream  data source to read from
 */
@OptIn(UnstableApi::class)
internal class BufferedDataSource(private val upstream: DataSource) : DataSource by upstream {

    private lateinit var stream: BufferedInputStream

    override fun open(dataSpec: DataSpec): Long {
        stream = BufferedInputStream(UpstreamInputStream(), BUFFER_SIZE)
        return upstream.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        stream.read(buffer, offset, length)

    // Kotlin doesn't delegate default methods of Java interfaces
    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders


    private inner class UpstreamInputStream : InputStream() {

        override fun read(): Int = throw UnsupportedOperationException()    // not used by BufferedInputStream

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            upstream.read(buffer, offset, length)

    }


    companion object {

        private const val BUFFER_SIZE = 64 * 1024

    }

}
