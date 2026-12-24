package io.github.scooper4711.chroniclekeeper.adventures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoverTableTest {
    private val enough = url("enough")
    private val upperLevel = url("upper-level")
    private val burntOfferings = url("burnt-offerings")
    private val skinsawMurders = url("skinsaw-murders")

    private fun url(name: String): String = "https://cdn.paizo.com/image/$name.jpg"

    private fun row(name: String, campaign: String = "PFS2", cover: String) = CoverTable.Row(campaign, name, cover)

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

    // The tests below are this port's own: the Swift reads its table from a bundle file, this one from text.

    private val file = """
        [
          {"campaign": "PFS2", "name": "PF2 Adventure: Sample Gathering", "cover": "https://example.com/a.jpg"},
          {"campaign": "PFS2", "name": "PF2 Adventure: Sample Gathering", "cover": "https://cdn.paizo.com/a.jpg",
           "extra": "a key this version doesn't know"},
          {"campaign": "NOPE", "name": "PF2 Adventure: Sample Unlisted", "cover": "https://cdn.paizo.com/b.jpg"}
        ]
    """.trimIndent()

    @Test
    fun aTableMadeFromItsFilesTextKeepsTheRowsThatHaveAllowedCoversAndKnownCampaigns() {
        val table = CoverTable.from(file)
        assertFalse(table.isEmpty)
        val played = "Adventure: Sample Gathering"
        assertEquals("https://cdn.paizo.com/a.jpg", table.cover(played, "PFS2"))
        assertNull(table.cover("Adventure: Sample Unlisted", "PFS2"))
    }

    @Test
    fun textThatIsNotTheTablesFileMakesAnEmptyTable() {
        val texts = listOf("", "<html>", "{}", "[{\"campaign\": \"PFS2\"}]", "[1, 2]")
        for (text in texts) {
            assertTrue(CoverTable.from(text).isEmpty, text)
        }
    }
}
