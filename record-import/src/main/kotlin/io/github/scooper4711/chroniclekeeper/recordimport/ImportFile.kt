package io.github.scooper4711.chroniclekeeper.recordimport

import java.security.MessageDigest

/** A file the player chose for an import. */
class ImportFile(
    /** For showing only: what a file is, its headings say. */
    val name: String,
    val data: ByteArray
) {
    /**
     * Names the file by what is in it. So an answer never applies to a file that was changed since, and what a line
     * adds has the same ID on every device and each time the preview is made.
     */
    val id: String = MessageDigest.getInstance("SHA-256").digest(data).take(ID_BYTES)
        .joinToString("") { byte -> (byte.toInt() and BYTE_MASK).toString(HEX).padStart(2, '0') }

    internal companion object {
        private const val ID_BYTES = 8
        private const val BYTE_MASK = 0xFF
        private const val HEX = 16
        private const val LINE_DIGITS = 7

        /** The ID of what one of its lines adds. With the zeros in front, IDs sort as the lines do. */
        fun idOfLine(number: Int, file: String): String = "import-$file-" + "$number".padStart(LINE_DIGITS, '0')
    }
}

/** How much one import takes, the same as in the Apple app. */
object ImportLimits {
    const val FILES = 50
    const val BYTES_PER_FILE = 4_000_000L
    const val BYTES_TOGETHER = 20_000_000L

    /**
     * The most lines of one file for a character, and the most purchases or sessions a character has afterward.
     * Nobody comes near it. Sums of money stay far from overflowing (`Money.LARGEST_AMOUNT` holds for one amount
     * only).
     */
    const val PER_CHARACTER = 2_000

    data class FileSize(val name: String, val bytes: Long)

    /** Why none of the files is read. */
    sealed interface Refusal {
        data class TooManyFiles(val count: Int, val limit: Int) : Refusal
        data class FileTooLarge(val name: String, val limit: Long) : Refusal
        data class TooLargeTogether(val limit: Long) : Refusal
    }

    /** Null when they can be read. Call it with the sizes the system gives, before a file is read. */
    fun refusal(files: List<FileSize>): Refusal? {
        val large = files.firstOrNull { it.bytes > BYTES_PER_FILE }
        return when {
            files.size > FILES -> Refusal.TooManyFiles(files.size, FILES)
            large != null -> Refusal.FileTooLarge(large.name, BYTES_PER_FILE)
            files.sumOf { it.bytes } > BYTES_TOGETHER -> Refusal.TooLargeTogether(BYTES_TOGETHER)
            else -> null
        }
    }
}
