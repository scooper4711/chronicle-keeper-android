package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.tabletopkit.files.AtomicFile
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.File
import java.io.IOException

/**
 * The folder of boon PDFs: one folder per character, one PDF per boon, named as the Boons tab names them.
 *
 * It is a `Boons` folder under the app's files folder (`under`), on this device only: the Swift's iCloud Drive folder
 * and its placeholders have no counterpart here (requirement A1.6), so `ICloudDocumentLibrary` is not ported and a
 * file is there when it exists.
 */
class BoonLibrary(val folder: File) {
    /**
     * Where each boon's PDF goes. Two boons of one character with the same name get paizo.com's reward key added,
     * so neither replaces the other.
     */
    fun fileURLs(boons: List<Boon>): Map<String, File> {
        val groups = boons.groupingBy { "${it.characterName}|${it.name}" }.eachCount()
        val files = LinkedHashMap<String, File>()
        for (boon in boons) {
            val isShared = (groups["${boon.characterName}|${boon.name}"] ?: 0) > 1
            val name = if (isShared) "${boon.name} (${rewardKey(boon)})" else boon.name
            files[boon.id] = File(File(folder, fileName(boon.characterName)), fileName(name) + ".pdf")
        }
        return files
    }

    /** Whether the PDF is there. */
    fun hasFile(file: File): Boolean = file.exists()

    /** Writes a PDF, all or nothing. */
    fun save(data: ByteArray, to: File) {
        val operation = "Saving the boon ${to.nameWithoutExtension}"
        try {
            AtomicFile.write(to, data)
        } catch (error: IOException) {
            throw RepositoryError(operation, StorageError.describe("the file can't be written", error))
        }
    }

    companion object {
        /** The library under the app's files folder: `Boons`, as the Swift's local folder is. */
        fun under(localFolder: File): BoonLibrary = BoonLibrary(File(localFolder, "Boons"))

        /** A name that is safe as a file or folder name; "Boon" when nothing is left of it. */
        fun fileName(name: String): String {
            val cleaned = DocumentFileName.of(name)
            return if (cleaned == "File") "Boon" else cleaned
        }

        /** The last part of the boon's ID, which is paizo.com's reward key; empty when it has none. */
        private fun rewardKey(boon: Boon): String = boon.id.split("/").lastOrNull { it.isNotEmpty() }.orEmpty()
    }
}
