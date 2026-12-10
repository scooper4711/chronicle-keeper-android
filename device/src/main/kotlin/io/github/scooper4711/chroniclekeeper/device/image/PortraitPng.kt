package io.github.scooper4711.chroniclekeeper.device.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Cuts a picture down to a portrait: scaled to 512 pixels on its longest side and written as a PNG, the way the
 * Swift's `PortraitStore.save` does with a thumbnail (`kCGImageSourceCreateThumbnailWithTransform` turns a photo the
 * way its orientation says, so does this). Heavy: call it off the main thread.
 */
object PortraitPng {
    /** The PNG's bytes for the picture's, or null when the bytes are no picture Android can decode. */
    fun scaled(picture: ByteArray, maximum: Int = PortraitSizing.MAXIMUM_SIDE): ByteArray? {
        val size = sizeOf(picture) ?: return null
        val options = BitmapFactory.Options().apply { inSampleSize = PortraitSizing.sampleSize(size, maximum) }
        val decoded = BitmapFactory.decodeByteArray(picture, 0, picture.size, options) ?: return null
        val shown = oriented(decoded, orientationOf(picture))
        val target = PortraitSizing.fit(PortraitSizing.Size(shown.width, shown.height), maximum)
        val fitted = if (target == PortraitSizing.Size(shown.width, shown.height)) shown else {
            Bitmap.createScaledBitmap(shown, target.width, target.height, true)
        }
        return ByteArrayOutputStream().use { out ->
            if (fitted.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)) out.toByteArray() else null
        }
    }

    private fun sizeOf(picture: ByteArray): PortraitSizing.Size? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        return PortraitSizing.Size(bounds.outWidth, bounds.outHeight)
    }

    private fun orientationOf(picture: ByteArray): Int =
        try {
            ExifInterface(ByteArrayInputStream(picture))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: IOException) {
            // A picture without readable metadata is shown as it is.
            ExifInterface.ORIENTATION_NORMAL
        }

    /** The bitmap turned and flipped as its EXIF orientation says. */
    private fun oriented(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.preScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.preScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** PNG is lossless: the quality is ignored but the call asks for one. */
    private const val PNG_QUALITY = 100
}
