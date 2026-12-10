package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoAccountTest {
    private val snapshot = DemoAccount.snapshot()

    @Test
    fun everyDemoSessionBelongsToADemoCharacter() {
        val roster = CharacterRoster(snapshot.characters, snapshot.sessions)
        assertTrue(roster.unmatchedSessions.isEmpty())
        assertTrue(roster.characters.all { it.summary.number.startsWith(DemoAccount.PLAYER_NUMBER) })
    }

    @Test
    fun theDemoShowsEveryKindOfRow() {
        val sessions = DemoAccount.snapshot().sessions
        assertTrue(sessions.any { it.isGameMaster })
        assertTrue(sessions.any { it.reputation == null })
        val kinds = sessions.map { AdventureClassifier.kind(it.adventure) }.toSet()
        assertTrue(kinds.containsAll(listOf(AdventureKind.Scenario, AdventureKind.QuestSeries2, AdventureKind.Bounty)))
    }

    @Test
    fun anAdventureKeepsOneProductIDAcrossCharacters() {
        val lanternFair = DemoAccount.snapshot().sessions.filter { it.adventure.title.contains("Lantern Fair") }
        assertEquals(3, lanternFair.size)
        assertEquals(1, lanternFair.map { it.adventure.productID }.toSet().size)
    }

    @Test
    fun theSnapshotHasTheDemosCharactersSessionsAndBoons() {
        assertEquals(8, snapshot.characters.size)
        assertEquals(13, snapshot.sessions.size)
        assertEquals(4, snapshot.boons.size)
    }

    @Test
    fun theRosterHasEveryCharacterOfTheSnapshot() {
        val roster = CharacterRoster(snapshot.characters, snapshot.sessions)
        assertEquals(snapshot.characters.map { it.number }, roster.characters.map { it.id })
    }
}
