package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.storage.DocumentFileName
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

/** What the player answered where a whole file leaves a question open. */
@Serializable
data class FileAnswers(val decimalMark: NumberText.DecimalMark? = null, val dayOrder: DayText.Order? = null) {
    /** In the order a preview asks them. */
    enum class Question { DayOrder, DecimalMark }
}

/**
 * Reads the numbers and dates of a table. A file is written by one program, so the numbers of all its columns settle
 * the decimal mark together, and so do its dates.
 */
internal class CellParser(table: CSVTable, numbers: List<Column>, days: List<Column>, answers: FileAnswers) {
    private val decimalMark = answers.decimalMark
        ?: NumberText.decimalMark(numbers.flatMap(table::texts).map(::withoutUnit))
    private val dayOrder = answers.dayOrder ?: DayText.order(days.flatMap(table::texts))

    /** A number outside the limits is as unreadable as a word, and keeps the text the file has for it. */
    fun number(text: String, limits: ClosedRange<BigDecimal>, shown: String = text): Cell<BigDecimal> {
        val read = decimalMark?.let { mark -> { NumberText.value(text, mark) } }
        val number = cell(NumberText.meaning(text), shown, read)
        return if (number.value?.let { it in limits } ?: true) number else Cell.Unreadable(shown)
    }

    fun amount(text: String): Cell<Amount> {
        val units = number(withoutUnit(text), Limits.amount, shown = text)
        // No currency has anything smaller than a hundredth, a copper piece.
        val isWhole = (units.value?.stripTrailingZeros()?.scale() ?: 0) <= 2
        return if (isWhole) units.map(::Amount) else Cell.Unreadable(text)
    }

    fun day(text: String): Cell<LocalDate> =
        cell(DayText.meaning(text), text, dayOrder?.let { order -> { DayText.day(text, order) } })

    /** `read` reads what could mean two things, by what the file's other cells say; null when they say nothing. */
    private fun <T : Any> cell(meaning: Meaning<T>, shown: String, read: (() -> T?)?): Cell<T> = when (meaning) {
        is Meaning.Clear -> Cell.Value(meaning.value)
        Meaning.None -> Cell.Unreadable(shown)
        Meaning.Ambiguous ->
            if (read == null) Cell.Ambiguous(shown) else read()?.let { Cell.Value(it) } ?: Cell.Unreadable(shown)
    }

    private companion object {
        val units = listOf("credits", "credit", "cr", "gp")

        fun withoutUnit(text: String): String {
            val unit = units.firstOrNull { text.endsWith(it, ignoreCase = true) } ?: return text
            return text.dropLast(unit.length)
        }
    }
}

/** Reads the cells of one line. */
internal class LineReader(private val line: CSVTable.Line, private val parser: CellParser) {
    fun text(column: Column): Cell<String> = cell(column) { Cell.Value(FormulaGuard.unguarded(it)) }

    /** A name or an ID, which is never long. */
    fun shortText(column: Column): Cell<String> = cell(column) { text ->
        val plain = FormulaGuard.unguarded(text)
        if (plain.toByteArray().size <= Limits.TEXT_BYTES) Cell.Value(plain) else Cell.Unreadable(text)
    }

    /** A text with the spaces and blank lines around it, as the player left them. */
    fun exactText(column: Column): Cell<String> {
        val text = line.exactText(column.heading) ?: return Cell.Missing
        return if (text.isEmpty()) Cell.Empty else Cell.Value(FormulaGuard.unguarded(text))
    }

    /** A file's name below one of the backup's folders, with as many parts as such a name has. */
    fun fileName(column: Column, parts: Int): Cell<String> =
        text(column).map { name -> name.takeIf { DocumentFileName.isPlain(it, parts) } }

    fun number(column: Column, limits: ClosedRange<BigDecimal>): Cell<BigDecimal> =
        cell(column) { parser.number(it, limits) }

    /** A fraction isn't a whole number, and keeps the text the file has for it too. */
    fun whole(column: Column, limits: IntRange): Cell<Int> = cell(column) { text ->
        val range = BigDecimal.valueOf(limits.first.toLong())..BigDecimal.valueOf(limits.last.toLong())
        val whole = parser.number(text, range).map { if (it.scale() > 0) null else it.toInt() }
        if (whole is Cell.Unreadable) Cell.Unreadable(text) else whole
    }

    fun amount(column: Column): Cell<Amount> = cell(column, parser::amount)

    fun day(column: Column): Cell<LocalDate> = cell(column, parser::day)

    fun moment(column: Column): Cell<Instant> = cell(column) { text ->
        MomentText.instant(text)?.let { Cell.Value(it) } ?: Cell.Unreadable(text)
    }

    fun yesOrNo(column: Column): Cell<Boolean> = cell(column) { text ->
        when (text.lowercase()) {
            "yes", "y", "true", "x", "1" -> Cell.Value(true)
            "no", "n", "false", "0" -> Cell.Value(false)
            else -> Cell.Unreadable(text)
        }
    }

    /** A word of ours, whatever its case. */
    fun <Word : Enum<Word>> word(column: Column, words: List<Word>): Cell<Word> = cell(column) { text ->
        words.firstOrNull { it.name.equals(text, ignoreCase = true) }?.let { Cell.Value(it) } ?: Cell.Unreadable(text)
    }

    fun place(column: Column): Cell<LedgerPlace> = cell(column) { text ->
        LedgerPlace.of(text)?.let { Cell.Value(it) } ?: parser.day(text).map(LedgerPlace::Day)
    }

    private fun <T : Any> cell(column: Column, read: (String) -> Cell<T>): Cell<T> {
        val text = line.text(column.heading) ?: return Cell.Missing
        return if (text.isEmpty()) Cell.Empty else read(text)
    }
}

/** A moment as the files write it: "2026-12-31T18:30:00Z". */
internal object MomentText {
    fun text(moment: Instant): String = moment.truncatedTo(ChronoUnit.SECONDS).toString()

    fun instant(text: String): Instant? = try {
        Instant.parse(text).truncatedTo(ChronoUnit.SECONDS)
    } catch (noMoment: DateTimeParseException) {
        null
    }
}

/** XP to text and back: 4, 1.5. */
internal object DecimalText {
    fun text(number: Double): String = BigDecimal(number.toString()).stripTrailingZeros().toPlainString()
}
