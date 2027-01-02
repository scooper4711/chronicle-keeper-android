package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.storage.SavedFileError
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFileFormat
import java.io.File
import java.io.IOException
import java.util.Locale

/** The notes of the last imports, each in a numbered folder, where the byte copies are too until it is finished. */
internal class ImportShelf(private val folder: File, private val disk: ImportDisk) {
    /** The file the note is in says how far it is: a new name needs no room on the disk. */
    enum class State(val file: String) {
        Finished("finished.json"),
        Importing("importing.json"),
        TakingBack("taking-back.json")
    }

    /** Latest first. */
    val places: List<Place>
        get() = numbers().sortedDescending().map(::place)

    fun makePlace(): Place = place((numbers().maxOrNull() ?: 0) + 1)

    private fun numbers(): List<Int> = folder.list().orEmpty().mapNotNull { it.toIntOrNull() }

    private fun place(number: Int) = Place(File(folder, String.format(Locale.ROOT, "%06d", number)))

    inner class Place(private val folder: File) {
        /**
         * Byte copies of the record's files from before the import. They tell whether it wrote anything, so nothing
         * else may be put there.
         */
        val copies = File(folder, "before")

        /** The same from before it was finished later or taken back, in case that fails. */
        val laterCopies = File(folder, "before-the-rest")

        val state: State?
            get() = State.entries.firstOrNull { file(it).exists() }

        /**
         * Whether the app ended between the copies and the note. What a newer version put there isn't judged. A file
         * that `AtomicFile` was still writing has a name that starts with a dot.
         */
        val hasOnlyCopies: Boolean
            get() = folder.list().orEmpty().all { it == copies.name || it == laterCopies.name || it.startsWith(".") }

        /** Null when there is none, when it can't be read or when a newer version wrote it: it is left alone then. */
        val note: ImportNote?
            get() {
                val state = state ?: return null
                return try {
                    SavedFileFormat.decode(ImportNote.serializer(), file(state).readBytes())
                } catch (_: SavedFileError) {
                    null
                } catch (_: IOException) {
                    null
                }
            }

        /** After this, a power cut can't lose the note: its bytes and every name on the way to it are on the disk. */
        @Throws(IOException::class)
        fun start(note: ImportNote) {
            val text = SavedFileFormat.encode(ImportNote.serializer(), note)
            disk.write(file(State.Importing), text.toByteArray(Charsets.UTF_8))
            val shelf = this@ImportShelf.folder.absoluteFile
            for (each in listOfNotNull(folder, shelf, shelf.parentFile)) disk.sync(each)
        }

        /** The copies go once it is finished. */
        @Throws(IOException::class)
        fun move(to: State) {
            val from = state ?: return
            if (from == to) return
            disk.move(file(from), file(to))
            disk.sync(folder)
            if (to == State.Finished) for (each in listOf(copies, laterCopies)) each.deleteRecursively()
        }

        /**
         * The note goes first: copies without one are cleared away at the next start. A note that can't be deleted
         * keeps its copies, which tell the next start whether anything was written.
         */
        fun remove() {
            if (isNoteDeleted()) folder.deleteRecursively()
        }

        private fun isNoteDeleted(): Boolean = try {
            State.entries.map(::file).filter { it.exists() }.forEach(disk::delete)
            true
        } catch (_: IOException) {
            false
        }

        private fun file(state: State) = File(folder, state.file)
    }

    companion object {
        /** How many imports of a player can be taken back. */
        const val CAPACITY = 5
    }
}
