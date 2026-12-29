package io.github.scooper4711.chroniclekeeper.device.image

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.IOException

/** What a camera's photo says about how it is to be turned (its EXIF orientation), shared by every picture reader. */
internal object PhotoOrientation {
    /** The orientation the photo's metadata names; normal for a photo without readable metadata. */
    fun of(picture: ByteArray): Int =
        try {
            ExifInterface(ByteArrayInputStream(picture))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: IOException) {
            // A picture without readable metadata is shown as it is.
            ExifInterface.ORIENTATION_NORMAL
        }

    /** The bitmap turned and flipped as its EXIF orientation says. */
    fun applied(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = matrix(orientation)
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** The turning and flipping an EXIF orientation asks for; no change for a normal one. */
    fun matrix(orientation: Int): Matrix {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.preScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.preScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        }
        return matrix
    }
}
