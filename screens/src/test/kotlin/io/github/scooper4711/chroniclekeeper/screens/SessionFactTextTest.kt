package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals

/** The lines of a session's details (`SessionFactText`), from the demo's sessions changed one field at a time. */
class SessionFactTextTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val valeria: CharacterRecord = roster.characters.first { it.id == "123456-2001" }
    private val held: SessionProgress = valeria.sessions.first()
    private val plain: SessionProgress = valeria.sessions.last()

    private fun SessionProgress.with(change: (PlayedSession) -> PlayedSession) = copy(session = change(session))

    @Test
    fun theAdventureLineHasItsKindAndItsLevels() {
        assertEquals("Scenario \u00B7 Levels 1\u20134", SessionFactText.adventure(plain))
        assertEquals("Scenario \u00B7 Levels 7\u201310", SessionFactText.adventure(held))
        val single = plain.with { it.copy(adventure = it.adventure.copy(summary = LevelRange(5, 5).summaryText)) }
        assertEquals("Scenario \u00B7 Level 5", SessionFactText.adventure(single))
    }

    @Test
    fun theAdventureLineIsJustTheKindWithoutKnownLevels() {
        val unknown = plain.with { it.copy(adventure = AdventureReference("", "A Title", "")) }
        val other = unknown.copy(kind = AdventureKind.Other)
        assertEquals(AdventureKind.Other.displayName, SessionFactText.adventure(other))
    }

    @Test
    fun theLevelLineSaysWhereAHeldChronicleWasCredited() {
        assertEquals("Level ${plain.creditLevel} when played", SessionFactText.level(plain))
        // The demo's held Chronicle still waits; once applied, it says where it landed.
        assertEquals("Waits for level 7, played at level 1", SessionFactText.level(held))
        val applied = held.copy(waitsForLevel = null)
        assertEquals("Credited at level 7, played at level 1", SessionFactText.level(applied))
    }

    @Test
    fun theXpLineSaysWhatWasLostOrNotCounted() {
        assertEquals("4 XP awarded", SessionFactText.xp(plain))
        assertEquals("4 XP awarded, 1.5 lost", SessionFactText.xp(plain.copy(xpLost = 1.5)))
        val repeated = roster.characters.first { it.id == "123456-2002" }.sessions.first { it.duplicate != null }
        assertEquals("${repeated.xp.toInt()} XP awarded, not counted", SessionFactText.xp(repeated))
        assertEquals("4 XP awarded, not counted yet", SessionFactText.xp(held))
    }

    @Test
    fun theProgressLineSaysHowFarIntoTheLevel() {
        val into = plain.copy(creditProgress = 10.0, creditLevel = 3)
        assertEquals("10 of 12 XP into level 3", SessionFactText.progress(into, 12.0))
    }

    @Test
    fun theReputationLineNamesTheFactionWhenThereIsOne() {
        val session = plain.session
        assertEquals("", SessionFactText.reputation(session.copy(reputation = null)))
        assertEquals("4", SessionFactText.reputation(session.copy(reputation = 4.0, faction = "")))
        val named = session.copy(reputation = 4.0, faction = "Sample Faction")
        assertEquals("4 with Sample Faction", SessionFactText.reputation(named))
    }

    @Test
    fun thePointsLineSpellsOutTheGmCreditsWithTheirPlural() {
        val points = SessionPoints(12.0, 0.0, plain.session.campaign)
        assertEquals("12 Achievement Points", SessionFactText.points(points))
        assertEquals("12 Achievement Points \u00B7 1 GM credit", SessionFactText.points(points.copy(gmCredits = 1.0)))
        assertEquals("12 Achievement Points \u00B7 2 GM credits", SessionFactText.points(points.copy(gmCredits = 2.0)))
    }

    @Test
    fun theEventLineHasTheNameAndTheNumbersWhenThereAreSome() {
        val session = plain.session
        val event = session.copy(eventName = "Sample Con 2026", eventCode = "1234567", sessionNumber = 3)
        assertEquals("Sample Con 2026 \u00B7 Event 1234567, session 3", SessionFactText.event(event))
        assertEquals("Event 1234567, session 3", SessionFactText.event(event.copy(eventName = "")))
        assertEquals("Sample Con 2026", SessionFactText.event(event.copy(eventCode = "")))
        assertEquals("None", SessionFactText.event(event.copy(eventName = "", eventCode = "")))
    }
}
