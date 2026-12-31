package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** What the ledger says about an adventure's level (R5.16): the Swift's `LedgerLevelTextTests`, by name. */
class LedgerLevelTextTest {
    private val levels1To4 = "A Pathfinder Society Scenario designed for 1st- through 4th-level characters"
    private val levels3To6 = "A Pathfinder Society Scenario designed for 3rd- through 6th-level characters"
    private val hero = DemoAccount.snapshot().characters.first { it.id == LedgerCharacters.VALERIA }

    private fun session(
        day: Int,
        summary: String = levels1To4,
        isGameMaster: Boolean = false,
        title: String = "#6-${10 + day}: A Scenario"
    ) = PlayedSession(
        PlayedSessionFields(
            date = Instant.ofEpochSecond(1_780_000_000L + day * 86_400L),
            adventure = AdventureReference("product $title", title, summary),
            points = SessionPoints(4.0, if (isGameMaster) 1.0 else 0.0, Campaign.Pathfinder2),
            eventCode = "1234",
            sessionNumber = day,
            playerNumber = hero.id,
            characterName = hero.name,
            reputation = 4.0,
            isGameMaster = isGameMaster
        )
    )

    /** The line of the session of day 1, with one more session after it that gives `laterXP`. */
    private fun text(
        first: PlayedSession,
        xp: Double = 4.0,
        laterXP: Double? = null,
        wealth: CharacterWealth = CharacterWealth()
    ): String? {
        val later = session(2)
        val overrides = mapOf(first.keyWithinCharacter to SessionOverride(xp = xp)) +
            listOfNotNull(laterXP).associate { later.keyWithinCharacter to SessionOverride(xp = it) }
        val sessions = if (laterXP == null) listOf(first) else listOf(first, later)
        return text(first, sessions, CharacterSettings(startingLevel = 1, overrides = overrides, wealth = wealth))
    }

    private fun text(
        of: PlayedSession,
        among: List<PlayedSession>,
        settings: CharacterSettings = CharacterSettings()
    ): String? {
        val record = CharacterRoster(listOf(hero), among, mapOf(hero.id to settings)).characters.single()
        val group = WealthLedger(record).groups.first { it.id == of.keyWithinCharacter }
        return LedgerLevelText.of(assertIs<LedgerGroup.Place.Session>(group.place).progress, group.characterLevel)
    }

    private fun pregen(session: PlayedSession, timing: CreditTiming? = null) = CharacterWealth(
        pregenLevels = mapOf(session.keyWithinCharacter to 3),
        creditTimings = listOfNotNull(timing).associate { session.keyWithinCharacter to it.rawValue }
    )

    @Test
    fun anAdventureSaysTheLevelItWasPlayedAt() {
        assertEquals("Played at level 1", text(session(1)))
    }

    @Test
    fun aLevelGainedIsNamedAsReached() {
        assertEquals("Played at level 1, reached level 2", text(session(1), xp = 12.0))
    }

    @Test
    fun aHeldChronicleSaysWhereItWasCredited() {
        val held = session(1, levels3To6)
        assertEquals("Played at level 1, waits for level 3", text(held))
        assertEquals("Played at level 1, credited at level 3", text(held, laterXP = 24.0))
        assertEquals(
            "Played at level 1, credited at level 3, reached level 4", text(held, xp = 12.0, laterXP = 24.0)
        )
    }

    @Test
    fun aPregensLevelIsNotTheCharacters() {
        val played = session(1)
        assertEquals("Played as a level 3 pregen, credited at level 1", text(played, wealth = pregen(played)))
        assertEquals(
            "Played as a level 3 pregen, waits for level 3", text(played, wealth = pregen(played, CreditTiming.Held))
        )
    }

    @Test
    fun gmCreditIsNotCalledPlayed() {
        assertEquals("Credited at level 1", text(session(1, isGameMaster = true)))
        assertEquals("Waits for level 3", text(session(1, levels3To6, isGameMaster = true)))
    }

    @Test
    fun gmCreditThatDoesNotCountSaysNothing() {
        val played = session(1, title = REPEATED)
        val credit = session(2, title = REPEATED, isGameMaster = true)
        assertNull(text(credit, listOf(played, credit)))
    }

    @Test
    fun aRepeatThatDoesNotCountSaysOnlyHowItWasPlayed() {
        val credit = session(1, title = REPEATED, isGameMaster = true)
        val played = session(2, title = REPEATED)
        assertEquals("Played at level 1", text(played, listOf(credit, played)))
        val asPregen = CharacterSettings(wealth = pregen(played))
        assertEquals("Played as a level 3 pregen", text(played, listOf(credit, played), asPregen))
    }

    private companion object {
        const val REPEATED = "#6-08: A Repeated Scenario"
    }
}
