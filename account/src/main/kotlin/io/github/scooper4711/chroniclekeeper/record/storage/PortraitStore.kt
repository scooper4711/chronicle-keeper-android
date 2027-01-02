package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.tabletopkit.files.AtomicFile
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Locale
import java.util.UUID

/**
 * Keeps character portraits as PNG files named after the character number, in the `Portraits` folder under the app's
 * files folder (`under`).
 *
 * This is the file half of the Swift's `PortraitStore`: names, saving bytes, loading bytes, removing and listing.
 * Decoding a picture, scaling it down to 512 pixels (`maximumSide`) and writing it as a PNG is the app module's, where
 * Android's image classes are; it hands the PNG's bytes to `save`.
 */
class PortraitStore(val folder: File) {
    /** The file with this name; null for no name, and for anything but a plain name in the portraits' folder. */
    fun file(fileName: String): File? = if (DocumentFileName.isPlain(fileName)) File(folder, fileName) else null

    /**
     * Saves a portrait the app module has scaled and encoded as a PNG, and returns the file name to remember. Every
     * picture gets a new name, so views that show the old one notice the change.
     *
     * `suffix` makes the part after the character number: the first eight characters of a random ID, as in the Swift.
     */
    fun save(png: ByteArray, characterNumber: String, suffix: () -> String = ::randomSuffix): String {
        // The number comes from a web page: as a file name it holds no folder. A real number is unchanged by this.
        val name = "${DocumentFileName.of(characterNumber)}-${suffix()}.png"
        try {
            AtomicFile.write(File(folder, name), png)
        } catch (error: IOException) {
            throw PortraitError(
                "Saving the portrait for $characterNumber", StorageError.describe("the file can't be written", error)
            )
        }
        return name
    }

    /** The portrait's file when this device has it. */
    fun existingFile(name: String): File? = file(name)?.takeIf { it.exists() }

    /** The portrait's bytes; null when this device doesn't have it. */
    fun load(name: String): ByteArray? {
        val file = existingFile(name) ?: return null
        try {
            return file.readBytes()
        } catch (error: IOException) {
            throw PortraitError("Loading the portrait $name", StorageError.describe("the file can't be read", error))
        }
    }

    /** The names of the portraits kept, in order. */
    fun list(): List<String> = folder.listFiles()?.filter { it.isFile }?.map { it.name }?.sorted().orEmpty()

    /** Keeps a portrait that came from elsewhere under the name it has there; already scaled, so it is copied. */
    fun adopt(file: File, name: String) {
        val target = file(name)
        if (target == null || existingFile(name) != null) return
        try {
            Files.createDirectories(folder.toPath())
            Files.copy(file.toPath(), target.toPath())
        } catch (error: IOException) {
            throw PortraitError("Keeping the portrait $name", StorageError.describe("the file can't be copied", error))
        }
    }

    fun remove(name: String) {
        val file = existingFile(name) ?: return
        try {
            Files.delete(file.toPath())
        } catch (error: IOException) {
            throw PortraitError(
                "Removing the portrait $name", StorageError.describe("the file can't be removed", error)
            )
        }
    }

    companion object {
        /** The store under the app's files folder: `Portraits`. */
        fun under(localFolder: File): PortraitStore = PortraitStore(File(localFolder, "Portraits"))

        private fun randomSuffix(): String = UUID.randomUUID().toString().take(8).uppercase(Locale.ROOT)
    }
}
