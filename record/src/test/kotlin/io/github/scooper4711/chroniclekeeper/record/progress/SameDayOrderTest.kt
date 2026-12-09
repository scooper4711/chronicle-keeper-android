package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * paizo.com lists one day's sessions in the order they were reported, not played (#54): within a day, an adventure
 * for lower levels counts first.
 */
class SameDayOrderTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)
    private val day = SessionFactory.defaultDate
    private val higher = SessionFactory.session(
        title = "#6-10: Higher",
        summary = "A Pathfinder Society Scenario designed for 2nd- through 5th-level characters",
        date = SessionFactory.defaultDate, sessionNumber = 7
    )
    private val lower = SessionFactory.session(
        title = "#6-11: Lower", date = SessionFactory.defaultDate, sessionNumber = 8
    )

    /** Two 4 XP sessions on earlier days, oldest last as paizo.com lists them. */
    private val earlier: List<PlayedSession>
        get() = listOf(2, 1).map { number ->
            SessionFactory.session(
                title = SessionFactory.scenarioTitle(number),
                date = day.plusSeconds((number - 10) * 86_400L), sessionNumber = number
            )
        }

    /**
     * With 8 XP before the day, the 1st-4th level session takes the character to level 2 for the 2nd-5th level
     * one. paizo.com lists the lower one first, as the newest report, which alone would hold the higher one.
     */
    @Test
    fun aLevelUpDuringTheDayHoldsNoSession() {
        for (lowerReportedLast in listOf(true, false)) {
            val sameDay = if (lowerReportedLast) listOf(lower, higher) else listOf(higher, lower)
            val history = pathfinder.history(sameDay + earlier, CharacterSettings())
            val message = "lowerReportedLast $lowerReportedLast"
            assertEquals(listOf(7, 8, 2, 1), history.map { it.session.sessionNumber }, message)
            assertEquals(listOf(2, 1, 1, 1), history.map { it.levelWhenPlayed }, message)
            assertTrue(history.all { !it.isOutOfLevelRange }, message)
        }
    }

    @Test
    fun undatedSessionsKeepTheSitesOrder() {
        val undatedHigher = SessionFactory.session(
            title = "#6-10: Higher",
            summary = "A Pathfinder Society Scenario designed for 2nd- through 5th-level characters",
            date = null, sessionNumber = 7
        )
        val undatedLower = SessionFactory.session(title = "#6-11: Lower", date = null, sessionNumber = 8)
        val history = pathfinder.history(listOf(undatedLower, undatedHigher), CharacterSettings())
        assertEquals(listOf(8, 7), history.map { it.session.sessionNumber })
    }
}
