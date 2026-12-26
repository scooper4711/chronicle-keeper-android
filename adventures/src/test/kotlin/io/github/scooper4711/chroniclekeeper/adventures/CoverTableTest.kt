package io.github.scooper4711.chroniclekeeper.adventures

import kotlinx.serialization.SerializationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoverTableTest {
    private val enough = url("enough")
    private val upperLevel = url("upper-level")
    private val burntOfferings = url("burnt-offerings")
    private val skinsawMurders = url("skinsaw-murders")

    private fun url(name: String): String = "https://cdn.paizo.com/image/$name.jpg"

    private fun row(name: String, campaign: String = "PFS2", cover: String) =
        AdventureRow(campaign, name, cover = cover)

    /** A few of the shipped table's kind of adventures, under the names Warhorn gives them. */
    private val table = CoverTable(
        listOf(
            row("PFS2 7-01: Intro: Year of Sample\u2019s Spark\u2014Sample Enough", cover = enough),
            row(
                "PF2 Adventure: Trouble Under Sample Town, Part 1: Upper Level (from PF2 Sample Starter Box)",
                cover = upperLevel
            ),
            row("PF1 AP 001: Rise of the Sample Lords, Part 1: Sample Offerings", "PFS1", burntOfferings),
            row("PF1 AP 002: Rise of the Sample Lords, Part 2: The Sample Murders", "PFS1", skinsawMurders),
            // The same name under a campaign the app doesn't follow, which the table leaves out.
            row("Adventure: Trouble Under Sample Town", campaign = "OTHER1", cover = url("another-campaign"))
        )
    )

    private val lowerDungeon = "Sample Starter Box (Remastered Edition) - Sample Starter Box: " +
        "Trouble Under Sample Town - Lower Dungeon"

    @Test
    fun theSameNameFindsTheCoverHoweverItIsSpelled() {
        val played = "Intro to the Year of Sample\u2019s Spark\u2014Sample Enough"
        assertEquals(enough, table.cover(played, "PFS2"))
    }

    @Test
    fun aPartOfTheNameFindsTheCoverOfAnAdventureNamedDifferently() {
        assertEquals(upperLevel, table.cover(lowerDungeon, "PFS2"))
    }

    @Test
    fun aVolumeOfAnAdventurePathGetsItsOwnCover() {
        val second = "Pathfinder Adventure Path #2: The Sample Murders (Rise of the Sample Lords 2 of 6)"
        val unlisted = "Pathfinder Adventure Path #7: Something Else (Rise of the Sample Lords 7 of 6)"
        assertEquals(skinsawMurders, table.cover(second, "PFS1"))
        assertEquals(burntOfferings, table.cover(unlisted, "PFS1"))
    }

    @Test
    fun anotherCampaignsOrAnUnlikeAdventureHasNoCover() {
        assertNull(table.cover(lowerDungeon, "SFS1"))
        assertNull(table.cover("Pathfinder Adventure: Shadows at Sample", "PFS2"))
        assertNull(table.cover("Pathfinder Society Scenario", "PFS2"))
        assertNull(CoverTable.empty.cover(lowerDungeon, "PFS2"))
    }

    @Test
    fun theTableLeavesOutACoverKeptElsewhere() {
        val elsewhere = "https://i.imgur.com/sample.png"
        val table = CoverTable(listOf(row("PF2 Adventure: Sample March", cover = elsewhere)))
        assertTrue(table.isEmpty)
    }

    @Test
    fun theShippedTableHasTheCoversOfUnnumberedSessions() {
        assertFalse(CoverTable.bundled.isEmpty)
        val lowerDungeon = "Pathfinder Beginner Box (Remastered Edition) - Pathfinder Beginner Box: Menace Under " +
            "Otari - Lower Dungeon"
        assertNotNull(CoverTable.bundled.cover(lowerDungeon, "PFS2"))
        assertNotNull(CoverTable.bundled.cover("Starfinder Free RPG Day: Battle for Nova Rush", "SFS2"))
    }

    /** This port's own: a key a later file brings doesn't stop this version, and a file that isn't one does. */
    @Test
    fun theFilesTextIsReadAsRows() {
        val text = """[{"campaign": "PFS2", "name": "PF2 Adventure: Sample Gathering", "lowest": 1, "highest": 2,
            "cover": "https://cdn.paizo.com/a.jpg", "extra": "unknown"}, {"campaign": "PFS2", "name": "Bare"}]"""
        val rows = AdventureRow.read(text)
        assertEquals(listOf(1, null), rows.map { it.lowest })
        assertEquals("https://cdn.paizo.com/a.jpg", CoverTable(rows).cover("Adventure: Sample Gathering", "PFS2"))
        assertFailsWith<SerializationException> { AdventureRow.read("{}") }
    }
}
