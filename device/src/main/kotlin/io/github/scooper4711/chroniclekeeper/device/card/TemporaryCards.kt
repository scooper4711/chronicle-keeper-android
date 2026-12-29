package io.github.scooper4711.chroniclekeeper.device.card

import java.io.File
import java.io.IOException

/**
 * The temporary copies of personal PDFs in the cache folder's root: the card trimmer's, the card view's and the
 * chronicle sheet confirmation's, each deleted when it is done with. A process killed in between leaves one behind,
 * holding the card or a sheet; `sweep` removes those at the next start, so signing out still removes the card.
 */
object TemporaryCards {
    /** How the trimmer names its copy (`File.createTempFile` adds digits and the suffix). */
    const val TRIMMER_PREFIX = "card"

    /** How the card view names its copy. */
    const val VIEW_PREFIX = "card-view"

    /** How the chronicle sheet's confirmation names its copy of the sheet it shows. */
    const val SHEET_PREFIX = "sheet-confirming"

    const val SUFFIX = ".pdf"

    /**
     * The folder in the cache that the camera app is handed a file in (the FileProvider's `Sheet Pictures/`), the
     * prefix of that file's name and its suffix. A photo of a paper sheet is a personal document too: the picture is
     * deleted as soon as it is read, and `sweep` removes one that a killed process left.
     */
    const val PICTURE_FOLDER = "Sheet Pictures"
    const val PICTURE_PREFIX = "sheet-picture"
    const val PICTURE_SUFFIX = ".jpg"

    /**
     * How long before the start a photo may be and still be spared by `sweep`, in milliseconds (15 minutes). The
     * camera app can outlive this process: when Android ends it while the camera is open, the camera writes the photo
     * and the app restarts, and the sweep at that start must not delete the photo before its result arrives.
     */
    const val PICTURE_GRACE_MILLIS = 15 * 60 * 1000L

    /**
     * Deletes the card's copies in `cacheFolder` last written before `startedAt` (milliseconds since the epoch): a copy
     * this run has just made is in use and stays. Only plain files directly in the folder, never a folder.
     */
    fun sweep(cacheFolder: File, startedAt: Long) {
        sweep(cacheFolder, PREFIXES, SUFFIX, startedAt)
        val spared = startedAt - PICTURE_GRACE_MILLIS
        sweep(File(cacheFolder, PICTURE_FOLDER), listOf(PICTURE_PREFIX), PICTURE_SUFFIX, spared)
    }

    /**
     * Deletes a copy that is done with. One that can't be deleted is emptied, so that nothing personal stays in it, and
     * `sweep` tries again at a later start.
     */
    fun discard(file: File) {
        if (file.delete() || !file.exists()) return
        try {
            file.writeBytes(ByteArray(0))
        } catch (_: IOException) {
            // Not writable either: the sweep is what is left.
        }
    }

    private fun sweep(folder: File, prefixes: List<String>, suffix: String, startedAt: Long) {
        val leftovers = folder.listFiles { file -> isLeftover(file, prefixes, suffix, startedAt) } ?: return
        leftovers.forEach { it.delete() }
    }

    private fun isLeftover(file: File, prefixes: List<String>, suffix: String, startedAt: Long): Boolean =
        file.isFile && prefixes.any(file.name::startsWith) && file.name.endsWith(suffix) &&
            file.lastModified() < startedAt

    // The view's prefix starts with the trimmer's, so "card" covers both.
    private val PREFIXES = listOf(TRIMMER_PREFIX, SHEET_PREFIX)
}
