package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.setCreditTiming
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The player lets a held session count when it was played (R2.13), and the app says so for as long as it is so. Ported
 * from the Swift's `CountedBelowLevelTests`.
 */
class CountedBelowLevelTest {
    /** How a session applies: the four outcomes of R2.13's table. */
    private enum class Outcome { Applies, AppliesAtOnce, Waits, CountsBelow }

    private enum class Situation { PregenAtFirstLevel, GmCreditAtFirstLevel, AboveFirstLevel, InRange }

    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    private fun session(day: Int, summary: String = LEVELS_5_8, gmCredits: Double = 0.0): PlayedSession =
        SessionFactory.session(
            title = "#6-${10 + day}: A Scenario", summary = summary,
            points = SessionPoints(achievementPoints = 4.0, gmCredits = gmCredits, campaign = Campaign.Pathfinder2),
            date = SessionFactory.defaultDate.plusSeconds(day * 86_400L), sessionNumber = day
        )

    private fun settings(session: PlayedSession, startingLevel: Int = 1, timing: String?, pregen: Int? = null) =
        CharacterSettings(
            startingLevel = startingLevel,
            wealth = CharacterWealth(
                creditTimings = timing?.let { mapOf(session.keyWithinCharacter to it) }.orEmpty(),
                pregenLevels = pregen?.let { mapOf(session.keyWithinCharacter to it) }.orEmpty()
            )
        )

    private fun List<SessionProgress>.of(session: PlayedSession): SessionProgress =
        assertNotNull(firstOrNull { it.session.id == session.id })

    private fun progress(
        session: PlayedSession,
        settings: CharacterSettings,
        calculator: ProgressCalculator = pathfinder
    ): SessionProgress = calculator.history(listOf(session), settings).of(session)

    private fun outcome(progress: SessionProgress): Outcome = when {
        progress.waitsForLevel != null -> Outcome.Waits
        progress.countsBelowLevel -> Outcome.CountsBelow
        progress.hasFirstLevelChoice -> Outcome.AppliesAtOnce
        else -> Outcome.Applies
    }

    private fun progressIn(situation: Situation, timing: String?): SessionProgress {
        val session = session(1, gmCredits = if (situation == Situation.GmCreditAtFirstLevel) 1.0 else 0.0)
        return progress(
            session,
            when (situation) {
                Situation.PregenAtFirstLevel -> settings(session, timing = timing, pregen = 5)
                Situation.GmCreditAtFirstLevel -> settings(session, timing = timing)
                Situation.AboveFirstLevel -> settings(session, startingLevel = 3, timing = timing, pregen = 5)
                Situation.InRange -> settings(session, startingLevel = 5, timing = timing)
            }
        )
    }

    /**
     * The Guide lets a 1st-level character's player hold a higher pregen's Chronicle, also from an adventure for
     * 1st level (Stephen, 2026-12-22: "Offer a choice").
     */
    @Test
    fun aLevel3PregenInAnAdventureForLevels1To4CanBeHeld() {
        val summary = "A Pathfinder Society Scenario designed for 1st- through 4th-level characters"
        val played = session(1, summary = summary)
        val now = progress(played, settings(played, timing = null, pregen = 3))
        assertTrue(now.hasFirstLevelChoice && now.heldLevel == 3 && !now.isOutOfLevelRange && now.totalXP == 4.0)
        assertEquals(3, progress(played, settings(played, timing = "held", pregen = 3)).waitsForLevel)
        assertNull(progress(played, settings(played, timing = null, pregen = 1)).heldLevel)
    }

    /** R2.13's table, cell by cell: a row for each stored value, in the order of `Situation`. */
    @Test
    fun everyStoredValueInEverySituation() {
        val (applies, atOnce) = Outcome.Applies to Outcome.AppliesAtOnce
        val (waits, countsBelow) = Outcome.Waits to Outcome.CountsBelow
        val table = mapOf(
            null to listOf(atOnce, waits, waits, applies),
            "atOnce" to listOf(atOnce, atOnce, waits, applies),
            "held" to listOf(waits, waits, waits, applies),
            "whenPlayed" to listOf(atOnce, atOnce, countsBelow, applies),
            "a later version's" to listOf(atOnce, waits, waits, applies)
        )
        for ((timing, expected) in table) {
            val outcomes = Situation.entries.map { outcome(progressIn(it, timing)) }
            assertEquals(expected, outcomes, "${timing ?: "none"} in ${Situation.entries}")
        }
    }

    @Test
    fun itCountsInFullAtTheLevelWhenPlayed() {
        val session = session(1)
        val counted = progress(session, settings(session, startingLevel = 3, timing = "whenPlayed"))
        assertTrue(counted.totalXP == 4.0 && counted.xpLost == 0.0 && counted.creditLevel == 3)
        assertTrue(counted.heldLevel == 5 && counted.isOutOfLevelRange && counted.goldLevel == 3)
    }

    /**
     * At 1st level only a pregen's Chronicle and GM credit may apply early by the Guide: the character's own session
     * is flagged there too, in a first edition as in a second.
     */
    @Test
    fun theCharactersOwnSessionIsFlaggedAtFirstLevel() {
        val session = session(1)
        val campaigns = listOf(Campaign.Pathfinder1, Campaign.Pathfinder2, Campaign.Starfinder1, Campaign.Starfinder2)
        for (campaign in campaigns) {
            val calculator = ProgressCalculator(campaign)
            val counted = progress(session, settings(session, timing = "whenPlayed"), calculator)
            assertEquals(Outcome.CountsBelow, outcome(counted), campaign.shortName)
            val waiting = progress(session, settings(session, timing = "atOnce"), calculator)
            assertEquals(Outcome.Waits, outcome(waiting), campaign.shortName)
        }
    }

    /** The Guide's one early case awards gold for the earning character's level, not the pregen's. */
    @Test
    fun aPregensGoldIsForTheCharactersLevelWhenItCountsBelowThePregens() {
        val session = session(1, LEVELS_3_6)
        val counted = progress(session, settings(session, startingLevel = 3, timing = "whenPlayed", pregen = 5))
        assertTrue(counted.countsBelowLevel && !counted.isOutOfLevelRange)
        assertTrue(counted.heldLevel == 5 && counted.goldLevel == 3)
    }

    /**
     * The flag follows the reckoning, not what is stored: gone while the level is in range, back when an earlier
     * session is taken away.
     */
    @Test
    fun theFlagComesAndGoesWithTheReckoning() {
        val earlier = session(1, LEVELS_3_6)
        val later = session(2)
        val settings = settings(later, startingLevel = 3, timing = "whenPlayed")
            .withOverride(SessionOverride(xp = 24.0), earlier)
        val inRange = pathfinder.history(listOf(earlier, later), settings).of(later)
        assertTrue(outcome(inRange) == Outcome.Applies && inRange.heldLevel == null)
        assertEquals("", SessionCaption.note(inRange))
        val below = pathfinder.history(listOf(later), settings).of(later)
        assertEquals(Outcome.CountsBelow, outcome(below))
        assertEquals("(counted at level 3)", SessionCaption.note(below))
    }

    /**
     * A held session beside held GM credit, both applied since: letting the played one count from when it was played
     * flags that one alone, and the character ends with the same XP.
     */
    @Test
    fun lettingOneCountLeavesTheOtherHeldAndTheTotalAlone() {
        val credit = session(1, LEVELS_3_6, gmCredits = 1.0)
        val played = session(2, LEVELS_3_6)
        val catchUp = session(3, "Designed for levels 1\u20134")
        val sessions = listOf(catchUp, played, credit)
        val settings = CharacterSettings().withOverride(SessionOverride(xp = 24.0), catchUp)
        val before = pathfinder.history(sessions, settings)
        val held = before.of(played)
        assertTrue(before.of(credit).wasHeld && held.wasHeld && held.creditLevel == 3)
        val choosing = settings.wealth.setCreditTiming(CreditTiming.WhenPlayed, played.keyWithinCharacter)
        val after = pathfinder.history(sessions, settings.copy(wealth = choosing))
        val other = after.of(credit)
        assertTrue(other.wasHeld && other.waitsForLevel == null && !other.countsBelowLevel)
        assertTrue(after.of(played).countsBelowLevel && after.of(played).creditLevel == 1)
        assertEquals(listOf(32.0, 32.0), listOf(before, after).map { history -> history.maxOf { it.totalXP } })
    }

    /** Only a session the player let count says so: not an ordinary one, nor a pregen's applied at once. */
    @Test
    fun theListFlagsOnlyWhatThePlayerLetCount() {
        val session = session(1)
        val counted = progress(session, settings(session, startingLevel = 3, timing = "whenPlayed"))
        assertEquals("Scenario \u00B7 4 XP (counted at level 3)", SessionCaption.text(counted, false))
        val ordinary = progress(session, settings(session, startingLevel = 5, timing = null))
        assertEquals("Scenario \u00B7 4 XP", SessionCaption.text(ordinary, false))
        val atOnce = progress(session, settings(session, timing = null, pregen = 5))
        assertEquals("Scenario \u00B7 4 XP", SessionCaption.text(atOnce, false))
    }

    /** A repeat no Replay covers counts nowhere, so there is nothing to flag or to choose. */
    @Test
    fun aRepeatThatDoesntCountIsNotFlagged() {
        val first = session(1, LEVELS_3_6)
        val repeated = SessionFactory.session(
            title = first.adventure.title, summary = LEVELS_5_8,
            date = SessionFactory.defaultDate.plusSeconds(9 * 86_400L), sessionNumber = 9
        )
        val settings = settings(repeated, startingLevel = 3, timing = "whenPlayed")
        val progress = pathfinder.history(listOf(first, repeated), settings).of(repeated)
        assertFalse(progress.counts || progress.countsBelowLevel || progress.isOutOfLevelRange)
        assertNull(progress.heldLevel)
        assertEquals("(not counted)", SessionCaption.note(progress))
    }

    private companion object {
        const val LEVELS_5_8 = "A Pathfinder Society Scenario designed for 5th- through 8th-level characters"
        const val LEVELS_3_6 = "A Pathfinder Society Scenario designed for 3rd- through 6th-level characters"
    }
}
