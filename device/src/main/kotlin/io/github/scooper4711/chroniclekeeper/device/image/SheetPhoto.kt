package io.github.scooper4711.chroniclekeeper.device.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

/**
 * Makes a camera's photo of a paper chronicle sheet ready for `ChroniclePdf`: turned the way its orientation tag says
 * (a PDF knows no such tag), cut down to `SheetPhotoSizing.MAXIMUM_SIDE` and always written again as a JPEG. The new
 * JPEG is made from the pixels alone, so the place, time and device a camera notes in its photo can't come along into
 * a PDF that may be shared. Heavy: call it off the main thread.
 */
object SheetPhoto {
    private const val QUALITY = 90

    /** The upright picture; null when Android can't decode the bytes, or hasn't the memory for them. */
    fun upright(photo: ByteArray): UprightPicture? =
        try {
            decoded(photo)?.let { written(turned(it, PhotoOrientation.of(photo))) }
        } catch (_: OutOfMemoryError) {
            // An old phone with a huge photo: the user is told, rather than losing the app and what it was doing.
            null
        }

    private fun decoded(photo: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(photo, 0, photo.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = SheetPhotoSizing.sampleSize(maxOf(bounds.outWidth, bounds.outHeight))
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(photo, 0, photo.size, options)
    }

    /** Turned and cut down in one step, so that there are never more than two bitmaps of the photo in memory. */
    private fun turned(bitmap: Bitmap, orientation: Int): Bitmap {
        val scale = SheetPhotoSizing.scale(maxOf(bitmap.width, bitmap.height))
        val matrix = PhotoOrientation.matrix(orientation).apply { postScale(scale, scale) }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    private fun written(bitmap: Bitmap): UprightPicture? {
        val out = ByteArrayOutputStream()
        val isWritten = bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        val picture = if (isWritten) UprightPicture(bitmap.width, bitmap.height, out.toByteArray()) else null
        bitmap.recycle()
        return picture
    }
}
