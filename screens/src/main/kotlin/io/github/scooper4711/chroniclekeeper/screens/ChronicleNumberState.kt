package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate

/** What the app says about a Chronicle's number (`ChronicleNumberText`). */
object ChronicleNumberText {
    const val NONE = "None"
    val REFUSED = "Type a whole number from ${ChronicleNumbers.allowed.first} to ${ChronicleNumbers.allowed.last}."

    /** "Chronicle 7" in the small line under an adventure's title, where there is no column for it. */
    fun short(progress: SessionProgress): String? = progress.chronicleNumber?.let { "Chronicle $it" }

    /** "7" in the column, or a dash for a session that earned no Chronicle. */
    fun cell(progress: SessionProgress): String = progress.chronicleNumber?.toString() ?: "\u2013"

    /** What TalkBack reads for the column. */
    fun label(progress: SessionProgress): String =
        progress.chronicleNumber?.let { "Chronicle number $it" } ?: "No Chronicle number"
}

/** A session's Chronicle number on its page (`ChronicleNumberField`): typed by the player or counted by the app. */
data class ChronicleNumberState(
    /** The number the player typed; null while the app counts it. */
    val known: Int?,
    /** What the empty field shows in gray: the counted number, or "None". */
    val counted: String,
    /** Where the number comes from and what it did to the order; null when there is nothing to say. */
    private val source: String?,
    /** The other Chronicles with this number. */
    private val others: List<SameNumber>
) {
    /** The sentences under the field; empty when there is nothing to say. */
    fun note(formats: DayFormats): String = listOfNotNull(source, sameNumber(formats)).joinToString(" ")

    private fun sameNumber(formats: DayFormats): String? {
        if (others.isEmpty()) return null
        return "Also the number of ${listed(others.map { "${it.title} (${SessionDateText.day(it.date, formats)})" })}."
    }

    /** "A", "A and B" or "A, B, and C". */
    private fun listed(names: List<String>): String = when (names.size) {
        1 -> names.single()
        2 -> names.joinToString(" and ")
        else -> names.dropLast(1).joinToString(", ") + ", and ${names.last()}"
    }

    /** Another Chronicle that has the same number. */
    data class SameNumber(val title: String, val date: SessionDate)

    companion object {
        fun of(progress: SessionProgress, record: CharacterRecord) = ChronicleNumberState(
            known = progress.knownNumber,
            counted = progress.chronicleNumber?.toString() ?: ChronicleNumberText.NONE,
            source = listOfNotNull(origin(progress), order(progress)).joinToString(" ").ifEmpty { null },
            others = record.sessions
                .filter { it.chronicleNumber != null && it.chronicleNumber == progress.chronicleNumber }
                .filter { it.id != progress.id }
                .map { SameNumber(it.session.adventure.shownTitle, it.date) }
        )

        private fun origin(progress: SessionProgress): String? = when {
            progress.knownNumber != null -> null
            progress.chronicleNumber == null -> "A session that doesn't count has no Chronicle of its own."
            else -> "Counted by the app. If your Chronicle has another number, type it here."
        }

        private fun order(progress: SessionProgress): String? = progress.countedAfterNumber?.let {
            "Counted after Chronicle $it of the same day, because of their numbers."
        }
    }
}

/** A Chronicle number typed by hand: what the field shows for one, and what becomes of what was typed. */
object ChronicleNumberEntry {
    fun shown(known: Int?): String = known?.toString().orEmpty()

    fun commit(typed: String, known: Int?): TypedOutcome<Int> {
        val trimmed = typed.trim()
        val number = trimmed.toIntOrNull()?.takeIf { it in ChronicleNumbers.allowed }
        return when {
            trimmed == shown(known) -> TypedOutcome.Unchanged
            trimmed.isEmpty() -> TypedOutcome.Cleared
            number == null -> TypedOutcome.Refused(shown(known))
            else -> TypedOutcome.Saved(number, shown(number))
        }
    }
}
