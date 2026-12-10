package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Twelve made-up sessions of one character, a week apart with two on one day: two scenarios played below their own
 * range are held until the character catches up to level 3, then applied as a batch, in the order played, right
 * after the session that first reaches that level.
 */
class HeldSessionsRegressionTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    @Test
    fun heldSessionsApplyOnceTheCharacterCatchesUpToLevelThree() {
        val history = pathfinder.history(sessions(), CharacterSettings())

        val byApplyOrder = history.sortedBy { it.applyOrder }
        assertEquals(
            listOf(
                "#8-01: Sample Scenario A", "#8-03: Sample Scenario C",
                "Intro to the Year of Samples\u2014Sample Start (Day 1)",
                "Intro to the Year of Samples\u2014Sample Start (Day 2)",
                "#8-05: Sample Scenario E", "#8-06: Sample Scenario F", "Quest #2: Sample Quest",
                "Pathfinder Quest (Series 2) #11: Sample Feast", "#8-02: Sample Scenario B",
                "#8-04: Sample Scenario D", "Pathfinder Quest (Series 2) #12: Sample Infiltration",
                "#8-07: Sample Campaign Part 1: Sample Defection"
            ),
            byApplyOrder.map { it.session.adventure.title }
        )
        // The level the character was at walking in, before each session's own XP lands.
        assertEquals(listOf(1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3), byApplyOrder.map { it.creditLevel })
        assertEquals(
            listOf(4.0, 6.0, 10.0, 2.0, 6.0, 10.0, 11.0, 1.0, 5.0, 9.0, 11.0, 3.0),
            byApplyOrder.map { it.totalXP % 12 }
        )
        assertTrue(byApplyOrder.all { it.xpLost == 0.0 })

        val first = assertNotNull(history.firstOrNull { it.session.adventure.title == "#8-02: Sample Scenario B" })
        val second = assertNotNull(history.firstOrNull { it.session.adventure.title == "#8-04: Sample Scenario D" })
        assertTrue(first.isOutOfLevelRange && first.creditLevel == 3)
        assertTrue(second.isOutOfLevelRange && second.creditLevel == 3)
        // Nothing is actually lost: both held sessions still fit their own 3-6 range.
        assertEquals(39.0, history.fold(0.0) { total, progress -> total + progress.xp - progress.xpLost })
        assertEquals(4, pathfinder.level(39.0, startingLevel = 1).level)
    }

    private fun sessions(): List<PlayedSession> = firstHalf() + secondHalf()

    private fun firstHalf(): List<PlayedSession> = listOf(
        session("#8-01: Sample Scenario A", IN_RANGE, 4.0, week(0), 1),
        session("#8-02: Sample Scenario B", ABOVE_RANGE, 4.0, week(1), 2),
        session("#8-03: Sample Scenario C", IN_RANGE, 2.0, week(2), 3),
        session("#8-04: Sample Scenario D", ABOVE_RANGE, 4.0, week(3), 4),
        session("Intro to the Year of Samples\u2014Sample Start (Day 1)", IN_RANGE, 4.0, week(3), 5),
        session("Intro to the Year of Samples\u2014Sample Start (Day 2)", IN_RANGE, 4.0, week(4), 6)
    )

    private fun secondHalf(): List<PlayedSession> = listOf(
        session("#8-05: Sample Scenario E", IN_RANGE, 4.0, week(5), 7),
        session("#8-06: Sample Scenario F", IN_RANGE, 4.0, week(6), 8),
        session("Quest #2: Sample Quest", QUEST_1, 1.0, week(7), 9),
        session("Pathfinder Quest (Series 2) #11: Sample Feast", QUEST_2, 2.0, week(8), 10),
        session("Pathfinder Quest (Series 2) #12: Sample Infiltration", QUEST_2, 2.0, week(9), 11),
        session("#8-07: Sample Campaign Part 1: Sample Defection", IN_RANGE, 4.0, week(10), 12)
    )

    private fun session(title: String, summary: String, reputation: Double, date: java.time.Instant, number: Int) =
        SessionFactory.session(
            title = title, summary = summary, reputation = reputation, date = date, sessionNumber = number
        )

    /** A made-up day, so many weeks after the first session's. */
    private fun week(number: Long) =
        LocalDate.of(2026, 1, 3).plusWeeks(number).atStartOfDay(ZoneOffset.UTC).toInstant()

    private companion object {
        const val IN_RANGE = "A Pathfinder Society Scenario designed for 1st- through 4th-level characters"
        const val ABOVE_RANGE = "A Pathfinder Society Scenario designed for 3rd- through 6th-level characters"
        const val QUEST_1 = "A Pathfinder Society Quest designed for levels 1\u20134 (subtiers 1\u20132 and 3\u20134)"
        const val QUEST_2 = "A Pathfinder Society Quest designed for 1st- through 4th-level characters"
    }
}
