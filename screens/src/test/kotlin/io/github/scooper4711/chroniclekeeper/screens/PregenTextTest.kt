package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.progress.SessionCaption
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What a held Chronicle says (R2.6, R2.13), the Swift's words: one that still waits, marked as a pregen's or not, one
 * applied later, and a pregen's given at once to a 1st-level character. Built from the demo's held session, which
 * was played at level 1 and waits for level 7.
 */
class PregenTextTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val waiting: SessionProgress = roster.characters.first { it.id == "123456-2001" }.sessions.first()

    /** Marked as a level 8 pregen, and still waiting for level 7 (the character's level 1 is below the range). */
    private val waitingPregen = waiting.copy(pregenLevel = 8, wasHeld = true, waitsForLevel = 8, creditLevel = 8)

    /** Marked as a level 8 pregen and applied once the character reached level 8. */
    private val appliedLater = waitingPregen.copy(
        levelWhenPlayed = 6,
        waitsForLevel = null,
        isOutOfLevelRange = false,
        xpLost = 0.0
    )

    /** A level 8 pregen's Chronicle given to a 1st-level character: applied at once. */
    private val firstLevel = waiting.copy(
        pregenLevel = 8,
        wasHeld = false,
        waitsForLevel = null,
        creditLevel = 1,
        xpLost = 0.0
    )

    @Test
    fun anUnmarkedWaitingChronicleIsNotCountedYet() {
        assertEquals(
            "The character was level 1 when this was played, below the adventure's level range. The Guide to " +
                "Organized Play holds a Chronicle like this until the character reaches level 7. It applies then.",
            SessionExplanation.heldChronicle(waiting)
        )
        assertEquals("Waits for level 7, played at level 1", SessionFactText.level(waiting))
        assertEquals("4 XP awarded, not counted yet", SessionFactText.xp(waiting))
        assertEquals("", SessionExplanation.xp(waiting))
    }

    @Test
    fun aMarkedWaitingChronicleSaysWhichPregen() {
        assertEquals(
            "Played as a level 8 pregen. The Guide to Organized Play holds its Chronicle until the character " +
                "reaches level 8. It applies then.",
            SessionExplanation.heldChronicle(waitingPregen)
        )
        val cell = LevelCellState.of(waitingPregen)
        assertEquals("8*", cell.text)
        assertEquals("Waits for level 8, played at level 1", cell.label)
        assertEquals("(not counted yet)", SessionCaption.lostText(waitingPregen))
        assertEquals(
            ProgressCellState("\u2013", "Not applied yet", 0.0, isApplied = false),
            progressCell(waitingPregen)
        )
    }

    @Test
    fun aChronicleAppliedLaterSaysWhereItLanded() {
        assertEquals(
            "Played as a level 8 pregen. The Guide to Organized Play held its Chronicle until the character " +
                "reached level 8, and it applied then.",
            SessionExplanation.heldChronicle(appliedLater)
        )
        assertEquals("Credited at level 8, played at level 6", SessionFactText.level(appliedLater))
        val cell = LevelCellState.of(appliedLater)
        assertEquals("8*", cell.text)
        assertEquals("Credited at level 8: played at level 6, as a level 8 pregen", cell.label)
        assertEquals("4 XP awarded", SessionFactText.xp(appliedLater))
        assertEquals(true, progressCell(appliedLater).isApplied)
        assertEquals(8, appliedLater.goldLevel)
    }

    @Test
    fun aFirstLevelCharacterGetsThePregensChronicleAtOnce() {
        assertEquals(
            "Played as a level 8 pregen and given to a 1st-level character: the Chronicle applies at once, with " +
                "gold as if at 1st level.",
            SessionExplanation.heldChronicle(firstLevel)
        )
        val cell = LevelCellState.of(firstLevel)
        assertEquals("1*", cell.text)
        assertEquals("Credited at level 1: played at level 1, as a level 8 pregen", cell.label)
        assertEquals(1, firstLevel.goldLevel)
    }

    @Test
    fun aPregenChronicleInRangeAndAtOnceHasNothingToExplain() {
        val atOnce = firstLevel.copy(levelWhenPlayed = 9, creditLevel = 9, isOutOfLevelRange = false)
        assertEquals("", SessionExplanation.heldChronicle(atOnce))
        assertEquals(LevelCellState("9", "", "Level 9 when played"), LevelCellState.of(atOnce))
        assertEquals(8, atOnce.goldLevel)
    }

    private fun progressCell(progress: SessionProgress) = ProgressCellState.of(progress, perLevel = 12.0)
}
