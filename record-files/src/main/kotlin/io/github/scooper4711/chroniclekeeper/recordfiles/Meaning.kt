package io.github.scooper4711.chroniclekeeper.recordfiles

/** What a number or a date in a file means. What could mean two things is never guessed. */
sealed interface Meaning<out T : Any> {
    data class Clear<out T : Any>(val value: T) : Meaning<T>

    /** It means two things: the rest of the file settles which, or the player is asked. */
    data object Ambiguous : Meaning<Nothing>

    /** It is no number, or no day. */
    data object None : Meaning<Nothing>
}
