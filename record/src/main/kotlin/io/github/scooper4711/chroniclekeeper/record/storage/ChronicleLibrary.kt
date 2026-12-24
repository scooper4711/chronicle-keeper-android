package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.tabletopkit.files.AtomicFile
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Clock

/**
 * The folder of chronicle sheet PDFs the user has attached to their own sessions: one folder per character number,
 * one PDF per session, keyed by event and session number. Neither has the character's name in it, as the player can
 * rename a character on paizo.com: a refresh or a rename never loses the link. Unlike boons, these
 * never come from paizo.com: the user attaches a PDF or photographs a paper sheet.
 *
 * It is a `Chronicles` folder under the app's files folder (`under`), on this device only: the Swift's iCloud Drive
 * folder and its placeholders have no counterpart here (requirement A1.6), so a file is there when it exists.
 * `clock` says when a character sheet file was added (see `saveCharacterSheet`).
 */
class ChronicleLibrary(val folder: File, internal val clock: Clock = Clock.systemUTC()) {
    /**
     * Where a session's chronicle PDF goes: "123456-2001/1234567#2.pdf". The sheet of a session paizo.com
     * doesn't list yet waits in the pending folder (R1.14).
     */
    fun file(characterNumber: String, session: PlayedSession): File {
        session.unreportedID?.let { return pendingPlace(pendingFile(characterNumber, it)) }
        val characterFolder = File(folder, DocumentFileName.of(characterNumber))
        return File(characterFolder, DocumentFileName.of(session.keyWithinCharacter) + PDF)
    }

    /**
     * Where a pending sheet's PDF is: "Pending/123456-2001/<id>.pdf". The name is read back from the saved settings,
     * so one that isn't a folder and a file as `pendingFile` makes them has no place: null, where the Swift builds
     * whatever path the name says.
     */
    fun pendingSheet(pendingFile: String): File? {
        val parts = pendingFile.split("/")
        return if (parts.size == 2 && parts.all(DocumentFileName::isSafe)) pendingPlace(pendingFile) else null
    }

    private fun pendingPlace(pendingFile: String): File = File(File(folder, PENDING_FOLDER), "$pendingFile$PDF")

    /**
     * The sheets 1.0.0 filed by character name ("Name/1234567#2#Name.pdf"), by `PlayedSession.keyWithinCharacter`,
     * so a sheet is found whatever the character was called when it was attached. One player has one character in
     * a session, so the key alone tells whose it is.
     */
    fun namedFiles(): Map<String, File> {
        val candidates = LinkedHashMap<String, MutableList<File>>()
        // Built from `folder` rather than what listing it returns, as in the Swift.
        for (characterFolder in characterFolders()) {
            for (file in contents(characterFolder)) {
                val key = namedKey(file.name) ?: continue
                candidates.getOrPut(key) { mutableListOf() }.add(File(characterFolder, file.name))
            }
        }
        // iCloud names a conflicting copy "...#Name 2.pdf", and a copy that is not a conflict can't be told from it:
        // the shortest name is the original, whichever is listed first.
        val shortestFirst = compareBy<File>({ it.name.codePointCount(0, it.name.length) }, { it.name })
        return candidates.mapValues { (_, files) -> files.minWith(shortestFirst) }
    }

    /**
     * The sheets filed in each character's folder ("123456-2001/1234567#2.pdf"), by file name without ".pdf",
     * one for each folder that has one. The pending folder's sheets aren't among them.
     */
    fun filedSheets(): Map<String, List<File>> {
        val files = LinkedHashMap<String, MutableList<File>>()
        for (characterFolder in characterFolders().filter { it.name != PENDING_FOLDER }) {
            for (file in contents(characterFolder)) {
                val name = pdfName(file) ?: continue
                if (!isSessionFile(name)) continue
                files.getOrPut(name.dropLast(PDF.length)) { mutableListOf() }.add(File(characterFolder, name))
            }
        }
        return files
    }

    /** Moves a sheet 1.0.0 filed by name to where it goes now, and says where it is. One that can't be moved stays. */
    fun moveNamedFile(named: File, to: File): File = move(named, to)

    /** Moves a pending sheet to its session's place once paizo.com lists the session (R1.15), and says where it is. */
    fun adopt(pending: File, to: File): File = move(pending, to)

    /** Whether the PDF is there. */
    fun hasFile(file: File): Boolean = file.exists()

    /** Writes a PDF, all or nothing. */
    fun save(data: ByteArray, to: File) {
        val operation = "Saving the chronicle ${to.nameWithoutExtension}"
        try {
            AtomicFile.write(to, data)
        } catch (error: IOException) {
            throw RepositoryError(operation, StorageError.describe("the file can't be written", error))
        }
    }

    /** Removes a chronicle's PDF, if it has one. */
    fun remove(file: File) {
        if (!hasFile(file)) return
        try {
            Files.delete(file.toPath())
        } catch (error: IOException) {
            throw RepositoryError(
                "Removing the chronicle ${file.nameWithoutExtension}",
                StorageError.describe("the file can't be removed", error)
            )
        }
    }

    private fun move(file: File, to: File): File {
        if (!file.exists()) return file
        try {
            Files.createDirectories(to.absoluteFile.parentFile.toPath())
            Files.move(file.toPath(), to.toPath())
        } catch (error: IOException) {
            return file
        }
        removeIfEmpty(file.absoluteFile.parentFile)
        return to
    }

    /**
     * Removes a folder a sheet was moved out of once nothing is left in it. One that can't be removed is left: the
     * sheet has moved already, and an empty folder harms nothing.
     */
    @Suppress("kotlin:S899") private fun removeIfEmpty(oldFolder: File) {
        if (contents(oldFolder).isEmpty()) oldFolder.delete()
    }

    private fun characterFolders(): List<File> = contents(folder).map { File(folder, it.name) }

    companion object {
        internal const val PENDING_FOLDER = "Pending"
        private const val PDF = ".pdf"

        /** The library under the app's files folder: `Chronicles`, as the Swift's local folder is. */
        fun under(localFolder: File): ChronicleLibrary = ChronicleLibrary(File(localFolder, "Chronicles"))

        /**
         * How an unreported sheet's PDF is named under the pending folder: "123456-2001/<id>". A reading keeps this
         * name (`SheetReading.pendingFile`), so the file is found after the reading moved to its session.
         */
        fun pendingFile(characterNumber: String, id: String): String =
            "${DocumentFileName.of(characterNumber)}/${DocumentFileName.of(id)}"

        /** A folder's files and folders, in name order (the Swift leaves it open); none when it can't be read. */
        internal fun contents(folder: File): List<File> = folder.listFiles()?.sortedBy { it.name }.orEmpty()

        /** A file named "event#session#name.pdf", as the key "event#session"; null for any other name. */
        private fun namedKey(fileName: String): String? {
            if (!fileName.endsWith(PDF)) return null
            val parts = fileName.dropLast(PDF.length).split("#", limit = 3)
            return if (parts.size == 3) "${parts[0]}#${parts[1]}" else null
        }

        /** "1234567#2.pdf": a session's key, with no character's name after it as 1.0.0 filed them. */
        private fun isSessionFile(name: String): Boolean = name.split("#").size == 2

        /** The PDF's own name; null for any other file. */
        private fun pdfName(file: File): String? = file.name.takeIf { it.endsWith(PDF) }
    }
}
