package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Sorting and filtering the character list, as the Swift's `CharacterListTests`. */
class CharacterListTest {
    private val lastSession: Instant = Instant.ofEpochSecond(1_780_000_000)

    /**
     * Three Pathfinder characters and one Starfinder character. Zed is level 5 and played most recently, Amara is
     * level 3, Bo (number 2010) never played; Vex plays Starfinder.
     */
    private fun roster(): CharacterRoster {
        val summaries = listOf(
            UnreportedFactory.summary("123456-2010", "Bo"),
            UnreportedFactory.summary("123456-2002", "Zed"),
            UnreportedFactory.summary("123456-2009", "Amara"),
            UnreportedFactory.summary("123456-701", "Vex", Campaign.Starfinder1)
        )
        val sessions = listOf(
            SessionFactory.session(date = lastSession, characterName = "Zed", playerNumber = "123456-2002"),
            SessionFactory.session(
                date = lastSession.minus(Duration.ofDays(30)),
                characterName = "Amara",
                playerNumber = "123456-2009"
            )
        )
        val settings = mapOf(
            "123456-2002" to CharacterSettings(startingLevel = 5),
            "123456-2009" to CharacterSettings(startingLevel = 3)
        )
        return CharacterRoster(summaries, sessions, settings)
    }

    private fun names(sort: CharacterSort, filter: CharacterFilter = CharacterFilter()): List<List<String>> =
        roster().sections(sort, filter).map { section -> section.characters.map { it.name } }

    private fun record(number: String, name: String = "A. Player"): CharacterRecord =
        CharacterRoster(listOf(UnreportedFactory.summary(number, name)), emptyList()).characters[0]

    @Test
    fun sortsEachGameOnItsOwn() {
        assertEquals(listOf(listOf("Zed", "Amara", "Bo"), listOf("Vex")), names(CharacterSort.Number))
        assertEquals(listOf(listOf("Amara", "Bo", "Zed"), listOf("Vex")), names(CharacterSort.Name))
        assertEquals(listOf(listOf("Zed", "Amara", "Bo"), listOf("Vex")), names(CharacterSort.Level))
        assertEquals(listOf(listOf("Zed", "Amara", "Bo"), listOf("Vex")), names(CharacterSort.LastPlayed))
    }

    @Test
    fun readsCharacterNumbersAsNumbers() {
        // As text "1001" comes before "701".
        val sorted = listOf(record("123456-1001"), record("123456-701")).sortedWith(CharacterSort.Number.comparator())
        assertEquals(listOf("123456-701", "123456-1001"), sorted.map { it.id })
    }

    @Test
    fun breaksTiesByNumber() {
        val sorted = listOf(record("123456-2002", name = "Same"), record("123456-2001", name = "Same"))
            .sortedWith(CharacterSort.Name.comparator())
        assertEquals(listOf("123456-2001", "123456-2002"), sorted.map { it.id })
    }

    @Test
    fun searchesNamesAndNumbers() {
        assertEquals(listOf(listOf("Amara")), names(CharacterSort.Name, CharacterFilter(searchText = "  ama ")))
        assertEquals(listOf(listOf("Vex")), names(CharacterSort.Name, CharacterFilter(searchText = "-701")))
        assertTrue(names(CharacterSort.Name, CharacterFilter(searchText = "nobody")).isEmpty())
    }

    @Test
    fun hidesAGame() {
        val filter = CharacterFilter(hiddenGames = setOf("PFS2"))
        assertEquals(listOf(listOf("Vex")), names(CharacterSort.Name, filter))
        assertTrue(filter.isNarrowing)
        assertTrue(!filter.shows(Campaign.Pathfinder2) && filter.shows(Campaign.Starfinder1))
    }

    @Test
    fun keepsALevelRange() {
        val filter = CharacterFilter(levels = LevelRange(lowest = 2, highest = 4))
        assertEquals(listOf(listOf("Amara")), names(CharacterSort.Name, filter))
        assertTrue(filter.isNarrowing)
        assertFalse(CharacterFilter(searchText = "Zed").isNarrowing)
    }

    @Test
    fun knowsWhenACharacterLastPlayed() {
        assertEquals(lastSession, roster().characters.first { it.name == "Zed" }.lastPlayed)
        assertNull(roster().characters.first { it.name == "Bo" }.lastPlayed)
    }

    @Test
    fun anOpenEndReachesTheFirstOrLastLevel() {
        assertNull(LevelEnds().range)
        assertEquals(LevelRange(lowest = 5, highest = 20), LevelEnds(lowest = 5).range)
        assertEquals(LevelRange(lowest = 1, highest = 4), LevelEnds(highest = 4).range)
    }

    @Test
    fun anEndChosenPastTheOtherPullsItAlong() {
        val raised = LevelEnds(lowest = 5, highest = 10).withLowest(15)
        assertEquals(LevelRange(lowest = 15, highest = 15), raised.range)
        assertEquals(LevelRange(lowest = 3, highest = 3), raised.withHighest(3).range)
    }

    @Test
    fun anyOnOneEndKeepsTheOther() {
        val openTop = LevelEnds(lowest = 5, highest = 10).withHighest(0)
        assertEquals(LevelRange(lowest = 5, highest = 20), openTop.range)
        assertNull(openTop.withLowest(0).range)
    }

    // Not in the Swift: Kotlin has no localizedStandardContains or localizedStandardCompare, so what they give
    // is pinned here.

    @Test
    fun aSearchIgnoresCaseAndAccentsInEveryLanguage() {
        val accented = record("123456-2001", name = "Ámara Için")
        val search = CharacterFilter(searchText = "AMA")
        assertTrue(search.shows(accented))
        assertTrue(CharacterFilter(searchText = "icin").shows(accented))
        assertFalse(CharacterFilter(searchText = "2001-").shows(accented))
    }

    @Test
    fun namesSortByTheirLettersAndNumbersAsAPersonReadsThem() {
        val sorted = listOf(record("123456-2001", "bo 10"), record("123456-2002", "Bo 9"), record("123456-2003", "Al"))
            .sortedWith(CharacterSort.Name.comparator())
        assertEquals(listOf("Al", "Bo 9", "bo 10"), sorted.map { it.name })
    }
}
