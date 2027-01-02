package io.github.scooper4711.chroniclekeeper.recordfiles

import java.time.Instant

/** Why a backup can't be restored at all. */
sealed class UnknownBackup(message: String) : Exception("Reading ${BackupFile.NAME}: $message") {
    /** Made by a later version, which has to be installed first. */
    class NewerFormat(val format: Int) : UnknownBackup("format $format is newer than ${BackupFile.CURRENT_FORMAT}")

    /** The file doesn't say what format it is. */
    class NoFormat : UnknownBackup("it doesn't say its format")
}

/** backup.csv: what the other files of a backup are, so that an older app doesn't misread a newer backup. */
data class BackupFile(
    val version: String,
    /** Null when the file doesn't say, or says it in a way that can't be read. */
    val saved: Instant?,
    /** Null when one of them is missing, so that there is nothing to compare with. */
    val counts: Counts?,
    val format: Int = CURRENT_FORMAT
) {
    /** How many lines and files the backup has, so that one that was cut short is noticed. */
    data class Counts(
        val characters: Int,
        val sessions: Int,
        val purchases: Int,
        /** The sheets, portraits and other files beside the tables. */
        val files: Int
    )

    private enum class Heading(override val heading: String) : Column {
        Format("Format"), App("App"), Version("Version"), Saved("Saved"),
        Characters("Characters"), Sessions("Sessions"), Purchases("Purchases"), Files("Files")
    }

    fun data(): ByteArray {
        val numbers = counts?.run { listOf(characters, sessions, purchases, files).map { "$it" } } ?: List(4) { "" }
        val about = listOf("$format", APP, version, saved?.let(MomentText::text).orEmpty())
        return CSVText.data(listOf(Heading.entries.map { it.heading }, about + numbers))
    }

    companion object {
        const val NAME = "backup.csv"

        /**
         * Goes up only when an older version would read a file wrongly. A new column needs none: an older version
         * names it and leaves it out.
         */
        const val CURRENT_FORMAT = 1
        private const val APP = "Chronicle Keeper for Android"

        /** What the file says, or an `UnknownBackup`. */
        fun of(table: CSVTable): BackupFile {
            val line = table.lines.firstOrNull() ?: throw UnknownBackup.NoFormat()
            val reader = LineReader(line, CellParser(table, emptyList(), emptyList(), FileAnswers()))
            val format = reader.whole(Heading.Format, 1..Int.MAX_VALUE).value ?: throw UnknownBackup.NoFormat()
            if (format > CURRENT_FORMAT) throw UnknownBackup.NewerFormat(format)
            return BackupFile(
                version = reader.text(Heading.Version).value.orEmpty(),
                saved = reader.moment(Heading.Saved).value,
                counts = counts(reader),
                format = format
            )
        }

        private fun counts(reader: LineReader): Counts? {
            val columns = listOf(Heading.Characters, Heading.Sessions, Heading.Purchases, Heading.Files)
            val numbers = columns.mapNotNull { reader.whole(it, 0..Int.MAX_VALUE).value }
            if (numbers.size != columns.size) return null
            val (characters, sessions, purchases, files) = numbers
            return Counts(characters, sessions, purchases, files)
        }
    }
}
