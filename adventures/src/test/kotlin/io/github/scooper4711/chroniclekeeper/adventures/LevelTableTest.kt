package io.github.scooper4711.chroniclekeeper.adventures

import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The levels the app ships with, for a session paizo.com gives none for (#152). Ported from `LevelTableTests`. */
class LevelTableTest {
    private val table = LevelTable(
        listOf(
            AdventureRow("PFS2", "PFS2 1-15: A Garden", 1, 4),
            AdventureRow("SFS2", "SFS2 1-15: A Ruin", 3, 4),
            AdventureRow("PFS2", "PF2 Adventure: The Long Road Home", 5, 7),
            AdventureRow("PFS2", "PFS2 7-01: Intro: Year of Tests", 1, 2),
            AdventureRow("PFS2", "PFS2 2-02: One Half", 1, 4),
            AdventureRow("PFS2", "PFS2 2-02: The Other Half", 5, 8),
            AdventureRow("PFS2", "PFS2 2-03: Without Levels"),
            AdventureRow("PFS2", "PFS2 2-06: Only a Lowest", lowest = 1),
            AdventureRow("PFS2", "PFS2 2-07: The Wrong Way Around", 4, 1),
            AdventureRow("DDAL", "DDAL 1-16: Another Game", 1, 4)
        )
    )

    @Test
    fun aNumberMatchesOnlyInsideItsCampaign() {
        assertEquals(LevelRange(1, 4), table.levels("#1-15: A Garden", "PFS2"))
        assertEquals(LevelRange(3, 4), table.levels("SFS2 #1-15: A Ruin", "SFS2"))
        assertNull(table.levels("#1-15: A Garden", "SFS1"))
    }

    /** An intro has a number only in the catalog. */
    @Test
    fun withoutANumberTheWholeNameMatches() {
        assertEquals(LevelRange(5, 7), table.levels("Adventure: The Long Road Home", "PFS2"))
        assertEquals(LevelRange(1, 2), table.levels("Intro to the Year of Tests", "PFS2"))
    }

    /** Where a cover would take the name most alike, levels stay unknown. */
    @Test
    fun whatIsNotCertainIsUnknown() {
        val titles = listOf(
            "The Long Road Home, Part 2", "The Long Road", "#2-02: One Half", "#2-03: Without Levels",
            "#2-06: Only a Lowest", "#2-07: The Wrong Way Around", "#1-16: Another Game", "#9-99: Unheard Of", ""
        )
        for (title in titles) assertNull(table.levels(title, "PFS2"), title)
        assertNull(table.levels("#1-16: Another Game", "DDAL"))
    }

    // The shipped file

    /** paizo.com names these too differently from Warhorn. */
    @Test
    fun theShippedFileKnowsPaizosOwnNames() {
        val upper = "Pathfinder Beginner Box (Remastered Edition) - Pathfinder Beginner Box: Menace Under Otari - " +
            "Upper Dungeon"
        assertEquals(LevelRange(1, 1), LevelTable.bundled.levels(upper, "PFS2"))
        assertEquals(
            LevelRange(1, 1), LevelTable.bundled.levels("Starfinder Free RPG Day: Battle for Nova Rush", "SFS2")
        )
    }

    @Test
    fun theShippedFileHasEachAdventureOnceWithLevelsACharacterCanHave() {
        val rows = AdventureRow.bundled
        assertTrue(rows.size > 1_000)
        assertEquals(rows.size, rows.map { it.campaign to it.name }.toSet().size)
        for (row in rows) {
            assertTrue(row.campaign in WarhornName.campaigns, row.name)
            assertEquals(row.lowest == null, row.highest == null, row.name)
            val levels = listOfNotNull(row.lowest, row.highest)
            assertTrue(levels == levels.sorted() && levels.all { it in 1..20 }, row.name)
        }
    }

    /** None is lost to another of the same number or name: a file that brings such a pair fails here first. */
    @Test
    fun theShippedFilesAdventuresAreFoundUnderTheirOwnNames() {
        val missing = AdventureRow.bundled.filter { row ->
            val lowest = row.lowest ?: return@filter false
            val highest = row.highest ?: return@filter false
            LevelTable.bundled.levels(WarhornName.paizoTitle(row.name), row.campaign) != LevelRange(lowest, highest)
        }
        assertEquals(emptyList(), missing.map { it.name })
    }

    /** The file is the Apple app's, byte for byte: `scripts/update-adventures.sh` writes it and its pin together. */
    @Test
    fun theShippedFileIsTheOneThePinNames() {
        val pin = File("../adventures.pin").readLines().filter { "=" in it }.associate {
            it.substringBefore("=") to it.substringAfter("=")
        }
        val bytes = checkNotNull(javaClass.getResourceAsStream("/adventures.json")).use { it.readBytes() }
        val sum = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        assertEquals(pin["sha256"], sum)
    }
}
