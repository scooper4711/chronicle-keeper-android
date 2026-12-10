package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoverTableTest {
    private val lowerDungeon = "Sample Starter Box (Remastered Edition) - Sample Starter Box: " +
        "Trouble Under Sample Town - Lower Dungeon"

    @Test
    fun theSameNameFindsTheCoverHoweverItIsSpelled() {
        val played = Covers.played("Intro to the Year of Sample\u2019s Spark\u2014Sample Enough")
        assertEquals(Covers.enough, Covers.table.cover(played))
    }

    @Test
    fun aPartOfTheNameFindsTheCoverOfAnAdventureNamedDifferently() {
        assertEquals(Covers.upperLevel, Covers.table.cover(Covers.played(lowerDungeon)))
    }

    @Test
    fun aVolumeOfAnAdventurePathGetsItsOwnCover() {
        val second = "Pathfinder Adventure Path #2: The Sample Murders (Rise of the Sample Lords 2 of 6)"
        val unlisted = "Pathfinder Adventure Path #7: Something Else (Rise of the Sample Lords 7 of 6)"
        assertEquals(Covers.skinsawMurders, Covers.table.cover(Covers.played(second, Campaign.Pathfinder1)))
        assertEquals(Covers.burntOfferings, Covers.table.cover(Covers.played(unlisted, Campaign.Pathfinder1)))
    }

    @Test
    fun anotherCampaignsOrAnUnlikeAdventureHasNoCover() {
        assertNull(Covers.table.cover(Covers.played(lowerDungeon, Campaign.Starfinder1)))
        assertNull(Covers.table.cover(Covers.played("Pathfinder Adventure: Shadows at Sample")))
        assertNull(Covers.table.cover(Covers.played("Pathfinder Society Scenario")))
        assertNull(CoverTable.empty.cover(Covers.played(lowerDungeon)))
    }

    @Test
    fun theTableLeavesOutACoverKeptElsewhere() {
        val elsewhere = "https://i.imgur.com/sample.png"
        val table = CoverTable(listOf(Covers.row("PF2 Adventure: Sample March", cover = elsewhere)))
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
        val played = Covers.played("Adventure: Sample Gathering")
        assertEquals("https://cdn.paizo.com/a.jpg", table.cover(played))
        assertNull(table.cover(Covers.played("Adventure: Sample Unlisted")))
    }

    @Test
    fun textThatIsNotTheTablesFileMakesAnEmptyTable() {
        val texts = listOf("", "<html>", "{}", "[{\"campaign\": \"PFS2\"}]", "[1, 2]")
        for (text in texts) {
            assertTrue(CoverTable.from(text).isEmpty, text)
        }
    }
}
