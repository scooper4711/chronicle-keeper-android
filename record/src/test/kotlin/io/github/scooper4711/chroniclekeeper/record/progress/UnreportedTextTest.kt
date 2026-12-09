package io.github.scooper4711.chroniclekeeper.record.progress

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnreportedTextTest {
    @Test
    fun theCaptionSaysWhenASheetWasAddedOnlyWhenItIsKnown() {
        assertEquals("Not reported yet", UnreportedText.caption(null))
        val caption = UnreportedText.caption(Instant.parse("2026-11-21T12:00:00Z"))
        assertTrue(caption.startsWith("Not reported yet \u00B7 added "))
    }

    @Test
    fun theTotalsNoteCountsTheSessionsPaizoDoesNotHave() {
        assertEquals("", UnreportedText.totalsNote(0))
        assertEquals("Includes 1 session paizo.com doesn't have yet", UnreportedText.totalsNote(1))
        assertEquals("Includes 3 sessions paizo.com doesn't have yet", UnreportedText.totalsNote(3))
    }

    @Test
    fun theRemovalMessageGrowsWithWhatDeletingMoves() {
        val plain = UnreportedText.removalMessage(purchases = 0, canAttach = false)
        assertEquals("Deleting removes the sheet, its XP and its gold from this character.", plain)
        assertTrue(UnreportedText.removalMessage(1, false).contains("The purchase made after it moves"))
        assertTrue(UnreportedText.removalMessage(2, false).contains("The 2 purchases made after it move"))
        assertTrue(UnreportedText.removalMessage(0, true).contains("attach the sheet to that adventure instead"))
    }

    @Test
    fun theElsewhereWordsNameTheAdventureAndTheCharacter() {
        val words = UnreportedText.elsewhere(adventure = "Sample Scenario", character = "Sample Hero")
        assertTrue(
            words.startsWith("paizo.com reported Sample Scenario for Sample Hero, with this sheet's event code.")
        )
    }

    @Test
    fun theBadgeWordsArePortedAsTheyAre() {
        assertEquals("Unreported", UnreportedText.BADGE)
        assertTrue(UnreportedText.BADGE_HELP.contains("It counts from your chronicle sheet"))
        assertTrue(UnreportedText.BANNER.endsWith("come from your chronicle sheet."))
        assertEquals("Repeat", DuplicateText.BADGE)
    }
}
