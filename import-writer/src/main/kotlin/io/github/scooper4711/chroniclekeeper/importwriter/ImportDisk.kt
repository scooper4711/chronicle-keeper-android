package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.tabletopkit.files.AtomicFile
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/** What writing an import does to the disk beside the record's own save. A test records the calls, or fails one. */
internal interface ImportDisk {
    /** Writes the whole file, and its folder if that is missing. Its bytes are on the disk afterward. */
    @Throws(IOException::class)
    fun write(file: File, bytes: ByteArray)

    /** Gives a file another name or place, over what is there. It needs no room, so a full disk allows it. */
    @Throws(IOException::class)
    fun move(from: File, to: File)

    @Throws(IOException::class)
    fun delete(file: File)

    /**
     * Waits until the folder's names are on the disk. Without it, a power cut can lose a file that was just made, or
     * bring an old name back, though the file's bytes were written out.
     */
    @Throws(IOException::class)
    fun sync(folder: File)
}

internal object DeviceDisk : ImportDisk {
    override fun write(file: File, bytes: ByteArray) = AtomicFile.write(file, bytes)

    override fun move(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    override fun delete(file: File) = Files.delete(file.toPath())

    /** Linux and macOS open a folder for reading like a file, and `force` is their `fsync`. */
    override fun sync(folder: File) {
        FileChannel.open(folder.toPath(), StandardOpenOption.READ).use { it.force(true) }
    }
}
