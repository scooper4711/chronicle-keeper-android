package io.github.scooper4711.chroniclekeeper.device.image

import io.github.scooper4711.chroniclekeeper.device.card.TemporaryCards
import io.github.scooper4711.chroniclekeeper.device.pdf.ChroniclePdf
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The files the camera app writes its photos of paper chronicle sheets to, and what becomes of a photo: a one-page
 * PDF. The photo is a personal document, so it is deleted as soon as it is read, whatever came of it, and
 * `TemporaryCards.sweep` removes one that a killed process left.
 */
class SheetPictures(cacheFolder: File, private val pdfOf: (ByteArray) -> ByteArray = ::pdfOfPhoto) {
    private val folder = File(cacheFolder, TemporaryCards.PICTURE_FOLDER)

    /** A new, empty file for the camera app to write to; null when it can't be made, as on a full device. */
    fun newFile(): File? =
        try {
            folder.mkdirs()
            File.createTempFile(TemporaryCards.PICTURE_PREFIX, TemporaryCards.PICTURE_SUFFIX, folder)
        } catch (_: IOException) {
            null
        }

    /** The PDF of the photo in `file`, which is deleted; empty when the photo can't be read or made into one. */
    suspend fun taken(file: File): ByteArray =
        try {
            val photo = withContext(Dispatchers.IO) { bytesOf(file) }
            // The photo goes before the slow part starts.
            TemporaryCards.discard(file)
            if (photo.isEmpty()) photo else withContext(Dispatchers.Default) { pdfOf(photo) }
        } finally {
            // Also when the page went away before the photo was read.
            TemporaryCards.discard(file)
        }

    private fun bytesOf(file: File): ByteArray =
        try {
            if (file.length() <= LARGEST_PHOTO) file.readBytes() else ByteArray(0)
        } catch (_: IOException) {
            ByteArray(0)
        }

    private companion object {
        /** In bytes. A phone's largest photos are about half of this. */
        const val LARGEST_PHOTO = 64 * 1024 * 1024L
    }
}

private fun pdfOfPhoto(photo: ByteArray): ByteArray =
    SheetPhoto.upright(photo)?.let(ChroniclePdf::of) ?: ByteArray(0)
