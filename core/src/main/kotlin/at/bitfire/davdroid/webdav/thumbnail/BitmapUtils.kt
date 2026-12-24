/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/**
 * Encodes a thumbnail as JPEG.
 *
 * @return JPEG file content
 */
internal fun Bitmap.toJpeg(): ByteArray {
    val baos = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.JPEG, 95, baos)
    return baos.toByteArray()
}
