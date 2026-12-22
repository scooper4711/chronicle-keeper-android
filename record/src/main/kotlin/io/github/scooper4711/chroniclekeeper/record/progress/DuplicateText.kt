package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The words for a repeat (R2.12): a session of an adventure the character already earned, which counts only when a
 * Replay covers it. Wherever the session's numbers show, so do these: a repeat must never pass for a session that
 * counts, nor a replayed one for a mistake.
 *
 * The words are ported as the Swift has them; they move to string resources with the screens.
 */
object DuplicateText {
    const val BADGE = "Repeat"

    /** What the repeat's badge says in full, to TalkBack and on a hover. */
    const val BADGE_HELP =
        "This character has already played this adventure. It counts only if you used a Replay on it."

    const val REPLAY_BADGE = "Replay"

    /** What the replay's badge says in full. */
    const val REPLAY_BADGE_HELP = "A Replay lets this character earn this adventure's rewards again."

    /**
     * The action that covers a repeat with a Replay, and the one that takes it off. Each starts with a verb, so
     * that neither reads as saying whether a Replay was used.
     */
    const val USE_REPLAY = "Mark Replay Used"
    const val REMOVE_REPLAY = "Remove Replay"

    /** Under the gold field of a repeat no Replay covers. */
    const val GOLD_NOTE = "Not counted: a repeat without a Replay. Purchases can only be moved out or removed."

    /** The small line under the title: "Already played Mar 4, 2025 · needs a Replay", or "Replay of Mar 4, 2025". */
    fun caption(duplicate: DuplicateCredit, isReplayed: Boolean): String {
        val day = day(duplicate.earlierDate)
        return if (isReplayed) "Replay of $day" else "Already played $day \u00B7 needs a Replay"
    }

    /** Why the session counts or doesn't, for its details and the XP's help. */
    fun explanation(duplicate: DuplicateCredit, isReplayed: Boolean): String {
        val day = day(duplicate.earlierDate)
        if (isReplayed) {
            return "This character played this adventure before, on $day. A Replay covers this session, so it " +
                "earns its rewards normally."
        }
        return "This character has already played this adventure, on $day. It counts only if you used a Replay " +
            "(40 Achievement Points) on this session. Otherwise contact Paizo to have it moved to another " +
            "character or stricken from this one. Until then it gives no XP, gold, access or rewards."
    }

    /** Under a purchase linked to such a repeat's Chronicle Sheet. */
    fun uncountedLink(link: AccessLink): String =
        "${link.sourceDescription} is a repeat without a Replay, so it gives no access. Link the first copy instead."

    /**
     * The warning before a sheet of an adventure the character already has is kept (R1.14): which session has it,
     * and when.
     */
    fun alreadyEarned(earlier: SessionProgress): String {
        val title = earlier.session.adventure.shownTitle
        val earlierDay = day(earlier.date)
        val when_ = if (earlier.session.isGameMaster) "GM credit, $earlierDay" else "played $earlierDay"
        val which = if (earlier.isReported) {
            "paizo.com already lists $title for this character ($when_)."
        } else {
            "This character already has a chronicle sheet of $title ($when_), not reported yet."
        }
        return which + " A character can earn an adventure's Chronicle only once, unless a Replay covers this " +
            "session, so check the scenario number."
    }

    /** Abbreviated, in the device's language and time zone, as Swift's `formatted(date: .abbreviated)` does. */
    private fun day(date: SessionDate): String {
        val day = date.day ?: return "an undated session"
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(day)
    }
}
