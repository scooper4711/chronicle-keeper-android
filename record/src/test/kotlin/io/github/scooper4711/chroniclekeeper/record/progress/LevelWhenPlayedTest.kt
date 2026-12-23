package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The level a character was when they played each session, and how held Chronicles are applied once they
 * catch up to their adventure's own range (see `CreditApplier`).
 */
class LevelWhenPlayedTest {
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    @Test
    fun eachSessionCountsTheXPOfTheOnesBefore() {
        val history = pathfinder.history(scenarios(listOf(4.0, 4.0, 4.0, 4.0)), CharacterSettings())
        assertEquals(listOf(4, 3, 2, 1), history.map { it.session.sessionNumber })
        assertEquals(listOf(2, 1, 1, 1), history.map { it.levelWhenPlayed })
    }

    @Test
    fun slowTrackSessionsLevelMoreSlowly() {
        val history = pathfinder.history(scenarios(listOf(2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 4.0)), CharacterSettings())
        assertEquals(listOf(2, 1, 1, 1, 1, 1, 1), history.map { it.levelWhenPlayed })
    }

    @Test
    fun aTrackOverrideMovesTheLaterLevels() {
        val sessions = scenarios(listOf(4.0, 4.0, 4.0, 4.0))
        val settings = CharacterSettings(
            overrides = mapOf(sessions[0].keyWithinCharacter to SessionOverride(track = Track.Slow))
        )
        val history = pathfinder.history(sessions, settings)
        assertEquals(listOf(1, 1, 1, 1), history.map { it.levelWhenPlayed })
    }

    @Test
    fun theStartingLevelCountsFromTheFirstSession() {
        val history = pathfinder.history(scenarios(listOf(4.0, 4.0, 4.0, 4.0)), CharacterSettings(startingLevel = 3))
        assertEquals(listOf(4, 3, 3, 3), history.map { it.levelWhenPlayed })
    }

    /** "Regardless of their starting level, characters begin play with 0 XP." */
    @Test
    fun secondEditionStartingLevels() {
        val cases = listOf(1 to 1, 3 to 3, 5 to 5, 7 to 7, 4 to 1, 9 to 1)
        for ((chosen, level) in cases) {
            val result = ProgressCalculator(Campaign.Starfinder2).level(0.0, startingLevel = chosen)
            assertEquals(level, result.level, "chosen $chosen")
            assertTrue(result.xp == 0.0 && result.xpIntoLevel == 0.0, "chosen $chosen")
        }
    }

    @Test
    fun xpCountsFromTheStartingLevel() {
        val result = pathfinder.level(30.0, startingLevel = 5)
        assertEquals(7, result.level)
        assertEquals(30.0, result.xp)
        assertEquals(6.0, result.xpIntoLevel)
    }

    @Test
    fun theStartingLevelStopsAtTheMaximum() {
        assertEquals(20, pathfinder.level(1_000.0, startingLevel = 7).level)
    }

    @Test
    fun aSessionWithoutADateCountsAsTheOldest() {
        val sessions = scenarios(listOf(4.0, 4.0, 4.0)) + SessionFactory.session(date = null, sessionNumber = 9)
        val history = pathfinder.history(sessions, CharacterSettings())
        assertEquals(listOf(3, 2, 1, 9), history.map { it.session.sessionNumber })
        assertEquals(listOf(2, 1, 1, 1), history.map { it.levelWhenPlayed })
    }

    @Test
    fun sessionsOnOneDayKeepTheSitesNewestFirstOrder() {
        val sessions = listOf(3, 2, 1).map { number ->
            SessionFactory.session(date = SessionFactory.defaultDate, sessionNumber = number)
        }
        val history = pathfinder.history(sessions, CharacterSettings())
        assertEquals(listOf(3, 2, 1), history.map { it.session.sessionNumber })
        assertEquals(listOf(1, 1, 1), history.map { it.levelWhenPlayed })
    }

    @Test
    fun creditAppliedAwayFromTheAdventuresLevelRangeIsFlagged() {
        val inRange = scenarios(listOf(4.0, 4.0, 4.0, 4.0))
        val heldChronicle = SessionFactory.session(
            title = "#6-20: A High-Level Scenario",
            summary = "A Pathfinder Society Scenario designed for 7th- through 10th-level characters",
            reputation = 4.0, date = SessionFactory.defaultDate.plusSeconds(5 * 86_400), sessionNumber = 5
        )
        val history = pathfinder.history(inRange + heldChronicle, CharacterSettings())
        assertEquals(5, history.first().session.sessionNumber)
        assertTrue(history.first().isOutOfLevelRange)
        // Below the range: credited at its lowest level, as if held until the character caught up to it.
        assertEquals(7, history.first().creditLevel)
        assertTrue(history.drop(1).all { !it.isOutOfLevelRange })
    }

    /**
     * Two adventures played at level 1 and 2 whose ranges start at level 3: the one for levels 3 to 6 shows
     * credited at level 3, the range's own lowest level, while the one in range keeps level 1.
     */
    @Test
    fun creditBelowTwoDifferentAdventuresBothClampToTheirOwnLowestLevel() {
        val lowScenario = SessionFactory.session(
            title = "#5-12: Sample Scenario B",
            summary = "A Pathfinder Society Scenario designed for 1st- through 4th-level characters",
            date = SessionFactory.defaultDate
        )
        val highScenario = SessionFactory.session(
            title = "#6-18: Sample Scenario C",
            summary = "A Pathfinder Society Scenario designed for 3rd- through 6th-level characters",
            date = SessionFactory.defaultDate.plusSeconds(86_400), sessionNumber = 2
        )
        val history = pathfinder.history(listOf(lowScenario, highScenario), CharacterSettings())
        assertEquals(listOf(1, 1), history.map { it.levelWhenPlayed })
        assertEquals(listOf(3, 1), history.map { it.creditLevel })
        assertEquals(listOf(true, false), history.map { it.isOutOfLevelRange })
    }

    /** The running total through each session, including a held Chronicle's XP once it's banked. */
    @Test
    fun totalXPRunsCumulatively() {
        val history = pathfinder.history(scenarios(listOf(4.0, 2.0, 4.0)), CharacterSettings())
        assertEquals(listOf(4.0, 6.0, 10.0), history.reversed().map { it.totalXP })
    }

    /** Credit progress is how far into `creditLevel` the character was walking in, before this session's own XP. */
    @Test
    fun creditProgressIsTheWalkInProgress() {
        val history = pathfinder.history(scenarios(listOf(4.0, 4.0, 4.0, 4.0)), CharacterSettings())
        assertEquals(listOf(0.0, 4.0, 8.0, 0.0), history.reversed().map { it.creditProgress })
    }

    /**
     * Only a *held* Chronicle (played below the adventure's own range) can lose XP: a big enough award can carry
     * it past the adventure's own highest level in one step, and the Guide's "a character's level cannot exceed
     * the level of any Chronicle applied to them" means the rest is lost. A session played in or above its own
     * range is never capped: "Normally, Chronicles are applied as soon as they are issued", in full.
     */
    @Test
    fun aHeldChronicleWithNothingToCatchItUpIsNeverApplied() {
        val held = SessionFactory.session(
            title = "#6-04: A Mid-Tier Scenario",
            summary = "A Pathfinder Society Scenario designed for 3rd- through 4th-level characters"
        )
        val settings = CharacterSettings(overrides = mapOf(held.keyWithinCharacter to SessionOverride(xp = 50.0)))
        val progress = assertNotNull(pathfinder.history(listOf(held), settings).firstOrNull())
        assertTrue(progress.isOutOfLevelRange)
        assertEquals(3, progress.creditLevel)
        assertEquals(3, progress.waitsForLevel)
        assertEquals(50.0, progress.xp)
        assertEquals(50.0, progress.xpLost)
        assertEquals(0.0, progress.totalXP)
    }

    /**
     * Once an ordinary session catches the character up to a held Chronicle's range, it's applied as a batch,
     * capped at that adventure's own highest level if its XP would otherwise carry the character past it.
     */
    @Test
    fun aHeldChronicleAppliedOnceCaughtUpCanStillLoseExcessXP() {
        val held = SessionFactory.session(
            title = "#6-04: A Mid-Tier Scenario",
            summary = "A Pathfinder Society Scenario designed for 3rd- through 4th-level characters",
            date = SessionFactory.defaultDate, sessionNumber = 1
        )
        val catchUp = SessionFactory.session(
            title = "#1-01: An Ordinary Session", date = SessionFactory.defaultDate.plusSeconds(86_400),
            sessionNumber = 2
        )
        val settings = CharacterSettings(
            overrides = mapOf(
                held.keyWithinCharacter to SessionOverride(xp = 50.0),
                catchUp.keyWithinCharacter to SessionOverride(xp = 24.0)
            )
        )
        val history = pathfinder.history(listOf(held, catchUp), settings)
        val heldResult = assertNotNull(history.firstOrNull { it.session.id == held.id })
        val catchUpResult = assertNotNull(history.firstOrNull { it.session.id == catchUp.id })
        assertEquals(1, catchUpResult.applyOrder)
        assertEquals(2, heldResult.applyOrder)
        // Credited at the level the character was at walking in, once caught up (3), not where it leaves them.
        assertEquals(3, heldResult.creditLevel)
        assertTrue(heldResult.xpLost > 25.9 && heldResult.xpLost < 26.1)
        assertEquals(1, heldResult.levelWhenPlayed)
        // Capped at the held Chronicle's own highest level (4), not past it.
        assertTrue(catchUpResult.totalXP + (heldResult.xp - heldResult.xpLost) < 48)
    }

    /**
     * Playing (or GMing) above an adventure's own range is ordinary, not a held Chronicle: no cap applies, so a
     * character well above an early scenario's range still banks its full XP, the way repeated low-tier play
     * (Starfinder Society's own scenarios, for instance) keeps leveling a character past that scenario's range.
     */
    @Test
    fun playingAboveAnAdventuresRangeIsNeverCapped() {
        val early = SessionFactory.session(
            title = "#1-01: An Early Scenario",
            summary = "A Pathfinder Society Scenario designed for 1st- through 2nd-level characters"
        )
        val settings = CharacterSettings(overrides = mapOf(early.keyWithinCharacter to SessionOverride(xp = 30.0)))
        val progress = assertNotNull(pathfinder.history(listOf(early), settings).firstOrNull())
        assertFalse(progress.isOutOfLevelRange)
        assertEquals(0.0, progress.xpLost)
        assertEquals(30.0, progress.xp)
    }

    /** Scenarios a day apart, oldest first, numbered from 1; slow track allowed (Pathfinder). */
    private fun scenarios(reputations: List<Double>): List<PlayedSession> =
        reputations.withIndex().map { (index, reputation) ->
            SessionFactory.session(
                title = SessionFactory.scenarioTitle(index + 1), reputation = reputation,
                date = SessionFactory.defaultDate.plusSeconds(index * 86_400L), sessionNumber = index + 1
            )
        }
}
