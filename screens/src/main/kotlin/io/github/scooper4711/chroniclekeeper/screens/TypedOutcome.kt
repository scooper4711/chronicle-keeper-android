package io.github.scooper4711.chroniclekeeper.screens

/** What becomes of the text typed in a field that saves by itself (`MoneyEntry`, `ChronicleNumberEntry`). */
sealed interface TypedOutcome<out V> {
    /** Nothing was changed: the text is what the field showed. */
    data object Unchanged : TypedOutcome<Nothing>

    /** The text was emptied: no value. */
    data object Cleared : TypedOutcome<Nothing>

    /** A new value, with the text the field shows for it now. */
    data class Saved<V>(val value: V, val text: String) : TypedOutcome<V>

    /** The text doesn't read as a value: the field shows `text`, what it had, again. */
    data class Refused(val text: String) : TypedOutcome<Nothing>
}
