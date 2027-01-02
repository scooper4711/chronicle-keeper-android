package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.adventures.AdventureCode
import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.adventures.PageText.SPACE
import java.time.LocalDate

/** Where a purchase or a sale belongs in the ledger, as a person writes it: after which adventure. */
sealed interface LedgerPlace {
    /** Before the first adventure, from the starting gold. */
    data object Start : LedgerPlace

    /** After the Chronicle with this number: 3 or #003. */
    data class Chronicle(val number: Int) : LedgerPlace

    /** After the first time the character played this adventure, by its code: "2-13", "Quest 14", "Bounty 10". */
    data class Adventure(val code: String) : LedgerPlace

    /** After the last adventure up to this day. */
    data class Day(val day: LocalDate) : LedgerPlace

    companion object {
        internal const val START_WORD = "start"
        private val chronicleNumber = Regex("#?([0-9]{1,3})")

        /** The session's key that an ID column names; empty for the starting gold. */
        fun key(id: String): String = if (id.equals(START_WORD, ignoreCase = true)) "" else id

        /** Null for a date, which needs the rest of its column, and for anything else. */
        internal fun of(text: String): LedgerPlace? {
            val number = chronicleNumber.matchEntire(text)?.let { PageText.integer(it.groupValues[1]) } ?: 0
            return when {
                text.lowercase() == START_WORD -> Start
                number > 0 -> Chronicle(number)
                else -> ScenarioText.code(text)?.let(::Adventure)
            }
        }
    }
}

/** An adventure's number as a file writes it. With the "#": a spreadsheet makes a date of a plain 2-13. */
internal object ScenarioText {
    private const val LATEST_SEASON = 99
    private val shortQuest = Regex("^[qQ]$SPACE*(?=#?[0-9])")
    private val shortBounty = Regex("^[bB]$SPACE*(?=#?[0-9])")
    private val season = Regex("([0-9]+)-([0-9]+)")

    fun text(code: String): String = AdventureCode.title(code)

    /**
     * The code as `AdventureClassifier` gives it ("2-13", "Quest 14"), also for the short Q14 and B10 that players'
     * own lists use. A title may follow the number.
     */
    fun code(text: String): String? {
        val words = text.replace(shortQuest, "Quest ").replace(shortBounty, "Bounty ")
        val code = AdventureCode.typed(words) ?: return null
        val (written, number) = season.matchEntire(code)?.destructured ?: return code
        val plain = PageText.integer(written)?.takeIf { it <= LATEST_SEASON } ?: return null
        return AdventureCode.typed("$plain-$number")
    }
}
