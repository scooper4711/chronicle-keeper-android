package io.github.scooper4711.chroniclekeeper.recordfiles

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Why a file can't be read as a table at all. One odd line is no such reason. */
sealed class UnreadableTable(message: String) : Exception("Reading a CSV file: $message") {
    /** The bytes aren't Unicode text: to read them anyway would be to guess at the letters. */
    class NotUnicode : UnreadableTable("it isn't Unicode text")

    /** A quotation mark opens a cell in this row, and none closes it. */
    class OpenQuote(val row: Int) : UnreadableTable("a quotation mark in row $row has no end")

    class Empty : UnreadableTable("it is empty")

    /** Two columns have this heading, so which one is meant can't be known. */
    class HeadingTwice(val heading: String) : UnreadableTable("two columns are called \"$heading\"")
}

/** Comma-separated text (#310 there): cells to text and back, as Excel and Google Sheets write and read it. */
object CSVText {
    /**
     * One row, with the number a spreadsheet shows beside it. A cell can hold several lines, so this isn't always
     * the line in the file.
     */
    data class Row(val number: Int, val cells: List<String>) {
        val isBlank: Boolean
            get() = cells.all { cell -> cell.all { it.isSpace() } }
    }

    /** Excel takes a file for UTF-8 only when it starts with this. */
    private const val BYTE_ORDER_MARK = '\uFEFF'
    private const val NEEDS_QUOTES = ",;\t\"\n\r"
    private val separators = listOf(',', ';', '\t')
    private val utf16Marks = listOf(listOf<Byte>(-1, -2), listOf<Byte>(-2, -1))

    /**
     * Every line ends the way the format's own standard (RFC 4180) and Excel want it. Every cell is guarded here, so
     * that no column can be forgotten: an ID can come from a stranger's file as well as a name.
     */
    fun data(rows: List<List<String>>): ByteArray {
        val lines = rows.map { cells -> cells.joinToString(",") { quoted(FormulaGuard.guarded(it)) } + "\r\n" }
        return (BYTE_ORDER_MARK + lines.joinToString("")).toByteArray()
    }

    /** The rows of a file, or an `UnreadableTable`. */
    fun rows(data: ByteArray): List<Row> {
        val text = text(data)
        val reader = CellReader(separator(text))
        text.forEach(reader::read)
        val rows = reader.finish()
        if (rows.all { it.isBlank }) throw UnreadableTable.Empty()
        return rows
    }

    private fun text(data: ByteArray): String {
        val charset = if (data.take(2) in utf16Marks) Charsets.UTF_16 else Charsets.UTF_8
        return decoded(data, charset).removePrefix(BYTE_ORDER_MARK.toString())
    }

    private fun decoded(data: ByteArray, charset: Charset): String = try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(data)).toString()
    } catch (notText: CharacterCodingException) {
        throw UnreadableTable.NotUnicode().apply { initCause(notText) }
    }

    /** A comma, a semicolon where the comma is the decimal mark, or a tab: what the first line has most of. */
    private fun separator(text: String): Char {
        val line = firstLine(text)
        return separators.maxByOrNull { separator -> line.count { it == separator } } ?: ','
    }

    /** The first line that says something, without what is inside quotation marks. */
    private fun firstLine(text: String): String {
        val line = StringBuilder()
        var isQuoted = false
        for (char in text) {
            if (char == '"') isQuoted = !isQuoted
            when {
                isQuoted -> continue
                char != '\n' && char != '\r' -> line.append(char)
                line.any { !it.isSpace() && it !in separators } -> break
                else -> line.setLength(0)
            }
        }
        return line.toString()
    }

    private fun quoted(cell: String): String {
        val needsQuotes = cell.any { it in NEEDS_QUOTES } || cell != cell.withoutSpacesAround()
        return if (needsQuotes) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
    }
}

/** White space as Unicode counts it, line breaks and the non-breaking spaces included. */
internal fun Char.isSpace(): Boolean =
    Character.isWhitespace(this) || Character.isSpaceChar(this) || this == '\u0085'

internal fun String.withoutSpacesAround(): String = trim { it.isSpace() }

/** Reads cells character by character. */
private class CellReader(private val separator: Char) {
    private enum class Place { CellStart, Plain, Quoted, AfterQuote }

    private var place = Place.CellStart
    private val cell = StringBuilder()
    private var cells = mutableListOf<String>()
    private val rows = mutableListOf<CSVText.Row>()
    private var endedOnReturn = false

    fun read(char: Char) {
        // A carriage return and a line feed end one row, not two.
        val isSecondHalf = char == '\n' && endedOnReturn
        endedOnReturn = false
        when {
            place == Place.Quoted -> if (char == '"') place = Place.AfterQuote else cell.append(char)
            char == '"' && place != Place.Plain -> openQuote()
            char == separator -> endCell()
            char == '\r' -> {
                endRow()
                endedOnReturn = true
            }
            char == '\n' -> if (!isSecondHalf) endRow()
            else -> {
                cell.append(char)
                place = Place.Plain
            }
        }
    }

    fun finish(): List<CSVText.Row> {
        if (place == Place.Quoted) throw UnreadableTable.OpenQuote(rows.size + 1)
        if (place != Place.CellStart || cells.isNotEmpty()) endRow()
        return rows
    }

    private fun openQuote() {
        // Two in a row inside quotes are one that belongs to the cell.
        if (place == Place.AfterQuote) cell.append('"')
        place = Place.Quoted
    }

    private fun endCell() {
        cells.add(cell.toString())
        cell.setLength(0)
        place = Place.CellStart
    }

    private fun endRow() {
        endCell()
        rows.add(CSVText.Row(rows.size + 1, cells))
        cells = mutableListOf()
    }
}
