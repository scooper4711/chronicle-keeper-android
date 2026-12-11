package io.github.scooper4711.chroniclekeeper.device.card

import java.io.File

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
     * Deletes the card's copies in `cacheFolder` last written before `startedAt` (milliseconds since the epoch): a copy
     * this run has just made is in use and stays. Only plain files directly in the folder, never a folder.
     */
    fun sweep(cacheFolder: File, startedAt: Long) {
        val leftovers = cacheFolder.listFiles { file -> isLeftover(file, startedAt) } ?: return
        leftovers.forEach { it.delete() }
    }

    private fun isLeftover(file: File, startedAt: Long): Boolean =
        file.isFile && PREFIXES.any(file.name::startsWith) && file.name.endsWith(SUFFIX) &&
            file.lastModified() < startedAt

    // The view's prefix starts with the trimmer's, so "card" covers both.
    private val PREFIXES = listOf(TRIMMER_PREFIX, SHEET_PREFIX)
}
