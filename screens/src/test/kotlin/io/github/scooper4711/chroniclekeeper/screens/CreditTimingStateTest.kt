package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The "Applies" menu on a session's page (R2.13, `CreditTimingMenu`): where it shows, for each kind of session, and
 * its label and choices. Built from the demo's Morrow, whose GM credit for a 3rd- to 6th-level adventure was given
 * at 1st level and applied at once, and whose 2nd- to 5th-level adventure played at 1st level was held.
 */
class CreditTimingStateTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val morrow: CharacterRecord = roster.characters.first { it.id == MORROW }
    private val credit: SessionProgress = morrow.sessions.first { it.session.keyWithinCharacter == CREDIT_KEY }
    private val played: SessionProgress = morrow.sessions.first { it.session.keyWithinCharacter == HELD_KEY }
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    private fun SessionDetailState.applies(): CreditTimingState? =
        facts.firstOrNull { it.kind == SessionFactKind.Applies }
            ?.let { assertIs<FactValue.CreditTimingChoice>(it.value) }?.timing

    private fun progress(session: PlayedSession, sessions: List<PlayedSession>, settings: CharacterSettings) =
        assertNotNull(pathfinder.history(sessions, settings).firstOrNull { it.session.id == session.id })

    private fun pregenSettings(session: PlayedSession, level: Int) =
        CharacterSettings(wealth = CharacterWealth(pregenLevels = mapOf(session.keyWithinCharacter to level)))

    // The gate, kind by kind

    @Test
    fun gmCreditGivenAtFirstLevelBelowTheRangeShowsTheMenu() {
        assertTrue(credit.session.isGameMaster && credit.levelWhenPlayed == 1 && credit.isOutOfLevelRange)
        assertTrue(CreditTimingState.offers(credit))
        assertNotNull(SessionDetails.of(credit, morrow).applies())
    }

    /** Her own session has no choice from the Guide, but the player may say that it counted (Stephen, 2026-12-24). */
    @Test
    fun aHeldSessionTheCharacterPlayedCanCountWhenPlayed() {
        assertTrue(played.wasHeld && played.levelWhenPlayed == 1 && played.isOutOfLevelRange)
        val menu = assertNotNull(SessionDetails.of(played, morrow).applies())
        assertEquals("Held until level 2", menu.label)
        assertEquals(listOf("When Played", "Hold Until Level 2"), menu.choices.map { it.text })
        assertEquals(listOf(CreditTiming.WhenPlayed, CreditTiming.Held), menu.choices.map { it.timing })
        assertEquals(listOf(false, true), menu.choices.map { it.isChecked })
    }

    /** Where the levels aren't known only the player can tell, so a pregen at 1st level has the choice (Apple #265). */
    @Test
    fun aPregenAtFirstLevelWithoutKnownLevelsShowsTheMenu() {
        val unknown = AdventureReference(productID = "", title = "#99-15: Not Published Yet", summary = "")
        val session = played.session.copy(adventure = unknown)
        val pregen = progress(session, listOf(session), pregenSettings(session, level = 4))
        assertFalse(pregen.isOutOfLevelRange)
        assertEquals("Now, at level 1", assertNotNull(CreditTimingState.of(pregen)).label)
        assertNull(CreditTimingState.of(progress(session, listOf(session), CharacterSettings())))
    }

    /** The Guide lets the player hold a higher pregen's Chronicle there too (Stephen, 2026-12-22: "Offer a choice"). */
    @Test
    fun aHigherPregenInRangeAtFirstLevelShowsTheMenu() {
        val summary = "A Pathfinder Society Scenario designed for 1st- through 4th-level characters"
        val session = played.session.copy(adventure = played.session.adventure.copy(summary = summary))
        val higher = progress(session, listOf(session), pregenSettings(session, level = 3))
        assertEquals("Now, at level 1", assertNotNull(CreditTimingState.of(higher)).label)
        assertNull(CreditTimingState.of(progress(session, listOf(session), pregenSettings(session, level = 1))))
    }

    @Test
    fun aPregenPlayedAtFirstLevelBelowTheRangeShowsTheMenu() {
        val session = played.session
        val pregen = progress(session, listOf(session), pregenSettings(session, level = 4))
        assertEquals(CreditTiming.AtOnce, pregen.creditTiming)
        assertEquals("Now, at level 1", assertNotNull(SessionDetails.of(pregen, morrow).applies()).label)
    }

    @Test
    fun anUnreportedSessionFollowsTheSameGate() {
        val unreported = credit.session.copy(unreportedID = "a", isGameMaster = false)
        assertFalse(unreported.isReported)
        val plain = progress(unreported, listOf(unreported), CharacterSettings())
        assertEquals("Held until level 3", assertNotNull(SessionDetails.of(plain, morrow).applies()).label)
        val pregen = progress(unreported, listOf(unreported), pregenSettings(unreported, level = 5))
        assertEquals("Now, at level 1", assertNotNull(SessionDetails.of(pregen, morrow).applies()).label)
    }

    /** A repeat no Replay covers is credited at no level of its own, so it isn't below the range: no menu. */
    @Test
    fun aDuplicateGmCreditHidesTheMenu() {
        val repeat = credit.session.copy(sessionNumber = 99, date = credit.session.date?.plusSeconds(86_400L))
        val duplicate = progress(repeat, listOf(credit.session, repeat), CharacterSettings())
        assertNotNull(duplicate.duplicate)
        assertFalse(duplicate.counts || duplicate.isOutOfLevelRange)
        assertNull(SessionDetails.of(duplicate, morrow).applies())
    }

    /** A first edition's guides weren't read for the choice at 1st level, but the player's word counts there too. */
    @Test
    fun firstEditionOffersOnlyWhenPlayed() {
        val session = credit.session
        val progress = ProgressCalculator(Campaign.Pathfinder1).history(listOf(session), CharacterSettings()).first()
        val menu = assertNotNull(CreditTimingState.of(progress))
        assertEquals(listOf(CreditTiming.WhenPlayed, CreditTiming.Held), menu.choices.map { it.timing })
    }

    @Test
    fun aCreditInRangeHidesTheMenu() {
        val settings = CharacterSettings(startingLevel = 3)
        val inRange = progress(credit.session, listOf(credit.session), settings)
        assertFalse(CreditTimingState.offers(inRange))
        assertNull(CreditTimingState.of(inRange))
    }

    @Test
    fun countedWhenPlayedTheLabelSaysSo() {
        val counted = played.copy(wasHeld = false)
        val menu = assertNotNull(CreditTimingState.of(counted))
        assertEquals("When played", menu.label)
        assertEquals(listOf(true, false), menu.choices.map { it.isChecked })
    }

    // The label and the choices

    @Test
    fun appliedAtOnceTheLabelSaysNowAndTheFirstChoiceIsChecked() {
        val menu = assertNotNull(CreditTimingState.of(credit))
        assertEquals("Now, at level 1", menu.label)
        assertEquals(listOf("Now, at Level 1", "Hold Until Level 3"), menu.choices.map { it.text })
        assertEquals(listOf(CreditTiming.AtOnce, CreditTiming.Held), menu.choices.map { it.timing })
        assertEquals(listOf(true, false), menu.choices.map { it.isChecked })
    }

    @Test
    fun heldTheLabelSaysUntilWhichLevel() {
        val menu = assertNotNull(CreditTimingState.of(credit.copy(wasHeld = true)))
        assertEquals("Held until level 3", menu.label)
        assertEquals(listOf(false, true), menu.choices.map { it.isChecked })
    }

    @Test
    fun aPregenAboveTheRangesLowestIsHeldUntilThePregensLevel() {
        val pregen = credit.copy(pregenLevel = 5, heldLevel = 5, wasHeld = true)
        val menu = assertNotNull(CreditTimingState.of(pregen))
        assertEquals("Held until level 5", menu.label)
        assertEquals("Hold Until Level 5", menu.choices.last().text)
    }

    @Test
    fun theMenuComesAfterTheTrackAndBeforeTheXP() {
        val kinds = SessionDetails.of(credit, morrow).facts.map { it.kind }
        assertEquals(kinds.indexOf(SessionFactKind.Level) + 2, kinds.indexOf(SessionFactKind.Applies))
        assertEquals(kinds.indexOf(SessionFactKind.Applies) + 1, kinds.indexOf(SessionFactKind.Xp))
    }

    private companion object {
        const val MORROW = "123456-2003"
        const val CREDIT_KEY = "90013#13"
        const val HELD_KEY = "90014#14"
    }
}
