package io.github.scooper4711.chroniclekeeper.importwriter

import java.io.File
import java.io.IOException

/** Byte copies of the files that hold the player's record, made before something writes them. */
internal class FileCopies(
    /** The record's files; none when it is only in memory, as in the demo. */
    private val record: List<File>,
    private val folder: File,
    private val disk: ImportDisk
) {
    private class Pair(val original: File, val copy: File) {
        fun isSame(): Boolean {
            if (!original.exists() || !copy.exists()) return original.exists() == copy.exists()
            return try {
                original.readBytes().contentEquals(copy.readBytes())
            } catch (_: IOException) {
                false
            }
        }
    }

    private val files: List<Pair> = record.map { Pair(it, File(folder, it.name)) }

    /** Whether the record's files are still, or again, what was copied, byte for byte. */
    val areSameAsRecord: Boolean
        get() = files.all { it.isSame() }

    /** Copies what there is, and reads the copies back. */
    @Throws(IOException::class)
    fun make() {
        folder.deleteRecursively()
        for (file in files.filter { it.original.exists() }) disk.write(file.copy, file.original.readBytes())
        if (folder.exists()) disk.sync(folder)
        if (!areSameAsRecord) throw IOException("Copying the record: a copy differs from its file")
    }

    /** Puts the copies in the place of the files that differ, and waits until that is on the disk. */
    @Throws(IOException::class)
    fun putBack() {
        val changed = files.filterNot { it.isSame() }
        if (changed.isEmpty()) return
        for (file in changed) {
            if (file.copy.exists()) disk.move(file.copy, file.original) else disk.delete(file.original)
        }
        syncRecord()
    }

    /** Waits until the record's files, as they were saved last, are on the disk under their names. */
    @Throws(IOException::class)
    fun syncRecord() {
        for (folder in record.mapNotNull { it.parentFile }.distinct().filter { it.exists() }) disk.sync(folder)
    }
}
