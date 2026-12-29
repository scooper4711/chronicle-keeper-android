package io.github.scooper4711.chroniclekeeper.device.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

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
        val shown = PhotoOrientation.applied(decoded, PhotoOrientation.of(picture))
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

    /** PNG is lossless: the quality is ignored but the call asks for one. */
    private const val PNG_QUALITY = 100
}
