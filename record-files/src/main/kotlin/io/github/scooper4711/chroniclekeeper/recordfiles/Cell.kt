package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.math.BigDecimal

/**
 * What one cell of a file says. Nothing is guessed and nothing is dropped quietly: what can't be read keeps its text
 * for the preview.
 */
sealed interface Cell<out T : Any> {
    val value: T?
        get() = null

    /** Whether it says something clear, which "nothing" is too. */
    val isReadable: Boolean
        get() = true

    /** The file has no such column, which never changes anything in the app. */
    data object Missing : Cell<Nothing>

    data object Empty : Cell<Nothing>

    data class Value<out T : Any>(override val value: T) : Cell<T>

    /** It means two things, and the rest of its column doesn't say which. */
    data class Ambiguous(val text: String) : Cell<Nothing> {
        override val isReadable: Boolean
            get() = false
    }

    data class Unreadable(val text: String) : Cell<Nothing> {
        override val isReadable: Boolean
            get() = false
    }

    /** The cell with its value changed; unreadable when `transform` makes nothing of it. */
    fun <Other : Any> map(transform: (T) -> Other?): Cell<Other> = when (this) {
        is Value -> transform(value)?.let { Value(it) } ?: Unreadable(value.toString())
        Missing -> Missing
        Empty -> Empty
        is Ambiguous -> this
        is Unreadable -> this
    }
}

/** A cell that can't be taken as it is, and why. */
data class CellTrouble(
    val heading: String,
    val text: String,
    /** The question about the whole file that would settle it; null when it can't be read at all. */
    val question: FileAnswers.Question? = null
)

/** Null when it says something clear. `question` is the one that settles such a cell when it means two things. */
fun Cell<*>.trouble(column: Column, question: FileAnswers.Question? = null): CellTrouble? = when (this) {
    Cell.Missing, Cell.Empty, is Cell.Value -> null
    is Cell.Ambiguous -> CellTrouble(column.heading, text, question)
    is Cell.Unreadable -> CellTrouble(column.heading, text)
}

/**
 * What the app then holds in place of `existing`, for a row whose ID the app knows: an empty cell empties it. A
 * missing column and a cell that can't be read leave it alone.
 */
internal fun <T : Any> Cell<T>.over(existing: T?): T? = when (this) {
    is Cell.Value -> value
    Cell.Empty -> null
    else -> existing
}

/** This map with what the cell says under `key`, by the same rule as `over`. */
internal fun <T : Any> Map<String, T>.settled(key: String, cell: Cell<T>): Map<String, T> {
    val value = cell.over(this[key]) ?: return this - key
    return this + (key to value)
}

/** An amount of money before its character's currency is known. Equal amounts are equal however they were written. */
class Amount(units: BigDecimal) {
    /** In gold pieces or credits. */
    val units: BigDecimal = units.stripTrailingZeros()

    /** Null when it has a fraction of a copper, or is more than the app can hold. */
    fun copper(currency: Currency): Long? = try {
        units.multiply(copperPerUnitOf(currency)).longValueExact()
    } catch (tooLargeOrFractional: ArithmeticException) {
        null
    }

    override fun equals(other: Any?): Boolean = other is Amount && units == other.units

    override fun hashCode(): Int = units.hashCode()

    override fun toString(): String = units.toPlainString()

    companion object {
        fun of(copper: Long, currency: Currency): Amount =
            Amount(BigDecimal.valueOf(copper).divide(copperPerUnitOf(currency)))

        private fun copperPerUnitOf(currency: Currency): BigDecimal =
            BigDecimal.valueOf(Money.copperPerUnitOf(currency))
    }
}
