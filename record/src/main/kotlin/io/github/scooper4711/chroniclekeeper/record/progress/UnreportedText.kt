package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The words that mark a session paizo.com doesn't list yet, and the totals that include one (R1.14): an
 * unreported session must never pass for a reported one.
 *
 * The words are ported as the Swift has them; they move to string resources with the screens.
 */
object UnreportedText {
    const val BADGE = "Unreported"

    /** What the badge says in full, to TalkBack and on a hover. */
    const val BADGE_HELP = "paizo.com doesn't list this session yet. It counts from your chronicle sheet."

    const val BANNER = "paizo.com doesn't list this session yet. Its XP and gold come from your chronicle sheet."

    /** The pattern the Swift's `Date.FormatStyle` shows a day with: "Nov 21". */
    const val DEFAULT_DAY_PATTERN = "MMM d"

    /**
     * The small line under an unreported adventure's title: "Not reported yet · added Nov 21". The Swift's day comes
     * out in the user's locale's order; `dayPattern` lets the app module give the locale's own (Android's
     * `DateFormat.getBestDateTimePattern`), which `record/` can't ask for, with the Swift's as the default.
     */
    fun caption(added: Instant?, dayPattern: String = DEFAULT_DAY_PATTERN): String {
        if (added == null) return "Not reported yet"
        val formatter = DateTimeFormatter.ofPattern(dayPattern, Locale.getDefault()).withZone(ZoneId.systemDefault())
        return "Not reported yet \u00B7 added ${formatter.format(added)}"
    }

    /** The adventures section's title: "Adventures (12)", or "Adventures (12 · 2 not reported)". */
    fun adventuresTitle(record: CharacterRecord): String {
        val unreported = record.unreportedCount
        val notReported = if (unreported == 0) "" else " \u00B7 $unreported not reported"
        return "Adventures (${record.sessions.size}$notReported)"
    }

    /** Under a level or a balance that counts unreported sessions; empty when it counts none. */
    fun totalsNote(count: Int): String = when {
        count < 1 -> ""
        count == 1 -> "Includes 1 session paizo.com doesn't have yet"
        else -> "Includes $count sessions paizo.com doesn't have yet"
    }

    /**
     * What removing an unreported sheet does, asked before it is done. `purchases` are those made after it;
     * `canAttach` says whether the character has a reported adventure without a sheet for it to go to.
     */
    fun removalMessage(purchases: Int, canAttach: Boolean): String {
        var message = "Deleting removes the sheet, its XP and its gold from this character."
        if (purchases == 1) message += " The purchase made after it moves to the end of the ledger."
        if (purchases > 1) message += " The $purchases purchases made after it move to the end of the ledger."
        if (canAttach) {
            message += " If paizo.com lists the session under another scenario number, attach the sheet to that " +
                "adventure instead, and it keeps everything."
        }
        return message
    }

    /** What to tell the user about an unreported sheet whose session seems to be reported for another character. */
    fun elsewhere(adventure: String, character: String): String =
        "paizo.com reported $adventure for $character, with this sheet's event code. Move the sheet there, or " +
            "keep waiting for the GM to correct the report."
}
