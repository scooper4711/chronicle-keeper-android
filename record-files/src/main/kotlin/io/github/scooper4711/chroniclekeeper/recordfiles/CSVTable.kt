package io.github.scooper4711.chroniclekeeper.recordfiles

/** A column of one of the files, by the heading the app writes. */
interface Column {
    val heading: String
}

/** A file's rows under their headings. Columns are found by heading, in any order, whatever the case and the spaces. */
class CSVTable private constructor(private val columns: Map<String, Int>, first: CSVText.Row, rest: List<CSVText.Row>) {
    /** One row below the headings. */
    class Line internal constructor(private val row: CSVText.Row, private val columns: Map<String, Int>) {
        /** The row's number in the spreadsheet. */
        val number: Int
            get() = row.number

        /** The cell without the spaces around it; empty when nothing is in it, null when there is no such column. */
        fun text(heading: String): String? = exactText(heading)?.withoutSpacesAround()

        /** The cell with its spaces and blank lines, for a text that has to come back as it was. */
        fun exactText(heading: String): String? = columns[plain(heading)]?.let { row.cells.getOrElse(it) { "" } }
    }

    /** The headings as the file writes them. */
    val headings: List<String> = first.cells.map { it.withoutSpacesAround() }.filter { it.isNotEmpty() }

    /** The rows that aren't blank. */
    val lines: List<Line> = rest.map { Line(it, columns) }

    fun has(heading: String): Boolean = plain(heading) in columns

    /** Every line's cell in this column; none when the file has no such column. */
    internal fun texts(column: Column): List<String> = lines.mapNotNull { it.text(column.heading) }

    /** The headings that none of `known` is, for the preview to name. */
    fun headingsBesides(known: List<String>): List<String> {
        val plainKnown = known.map(::plain).toSet()
        return headings.filter { plain(it) !in plainKnown }
    }

    companion object {
        /** The table in a file, or an `UnreadableTable`. */
        fun of(data: ByteArray): CSVTable {
            // There is a row: a file with none is refused as empty.
            val filled = CSVText.rows(data).filter { !it.isBlank }
            val columns = mutableMapOf<String, Int>()
            filled.first().cells.forEachIndexed { index, heading ->
                val name = plain(heading)
                if (name.isNotEmpty() && columns.put(name, index) != null) throw UnreadableTable.HeadingTwice(heading)
            }
            return CSVTable(columns, filled.first(), filled.drop(1))
        }

        /**
         * Without spaces and in lower case by Unicode's own rules: by the device's language, a Turkish "I" would
         * become another letter.
         */
        private fun plain(heading: String): String = heading.lowercase().filterNot { it.isSpace() }
    }
}

/** A file as the app writes it: the headings, and under them each line's cells, empty where a line has none. */
internal fun csvData(columns: List<Column>, lines: List<Map<out Column, String>>): ByteArray =
    CSVText.data(listOf(columns.map { it.heading }) + lines.map { cells -> columns.map { cells[it].orEmpty() } })
