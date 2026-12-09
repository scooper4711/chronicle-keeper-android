package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.record
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory.session
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * A duplicate's gold, access and words (R5.12). Three of the Swift suite's tests need the ledger and the access
 * options, which come with the wealth package (`port-notes.tsv`).
 */
class DuplicateWealthTest {
    private val record = record(
        listOf(
            session("#6-08: Sample Wheels", day = 1),
            session("#6-08: Sample Wheels", day = 2, isGameMaster = true)
        )
    )

    @Test
    fun theWordsSayWhenItWasPlayedAndWhatAReplayDoes() {
        val repeated = assertNotNull(record.sessions.firstOrNull { !it.counts })
        val duplicate = assertNotNull(repeated.duplicate)
        val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault())
            .format(assertNotNull(duplicate.earlierDate.day))
        assertEquals("Already played $day \u00B7 needs a Replay", DuplicateText.caption(duplicate, isReplayed = false))
        assertEquals("Replay of $day", DuplicateText.caption(duplicate, isReplayed = true))
        val explanation = DuplicateText.explanation(duplicate, isReplayed = false)
        assertTrue(explanation.startsWith("This character has already played this adventure, on $day. It counts only"))
        assertTrue(explanation.contains("contact Paizo"))
        assertTrue(DuplicateText.explanation(duplicate, isReplayed = true).contains("A Replay covers this session"))
        val undated = DuplicateCredit(earlierSessionID = "", earlierDate = SessionDate(day = null))
        assertEquals(
            "Already played an undated session \u00B7 needs a Replay",
            DuplicateText.caption(undated, isReplayed = false)
        )
        assertEquals("Scenario \u00B7 4 XP (not counted)", SessionCaption.text(repeated, showsReputation = false))
        val link = AccessLink(repeated.session, record)
        assertTrue(DuplicateText.uncountedLink(link).startsWith("Sample Hero's Chronicle Sheet for #6-08"))
    }
}
