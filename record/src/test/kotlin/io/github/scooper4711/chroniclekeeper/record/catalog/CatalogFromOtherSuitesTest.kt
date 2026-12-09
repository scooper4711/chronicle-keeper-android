package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.reading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** A test of the Swift `UnreportedSessionTests` that waited for the catalog and the finder. */
class UnreportedSessionCatalogTest {
    @Test
    fun itCountsAsPlayedInWhoCanPlay() {
        val record = UnreportedFactory.roster(mapOf("a" to reading())).characters[0]
        val adventure = AdventureEntry.published(Covers.published("#6-05: Sample Ashes"))
        assertEquals(
            Eligibility.AlreadyPlayed(SessionDate(SheetDay.date("2026-06-01"))),
            AdventureFinder.eligibility(record, adventure)
        )
    }
}

/** A test of the Swift `DuplicateCreditTests/OneProductTwoAdventuresTests` that waited for the catalog. */
class OneProductTwoAdventuresCatalogTest {
    private val box = "Sample Starter Box (Remastered Edition) - Sample Starter Box: Trouble Under Sample Town"

    private fun session(title: String, day: Int): PlayedSession = SessionFactory.session(
        title = title,
        points = SessionPoints(achievementPoints = 8.0, gmCredits = 1.0, campaign = Campaign.Pathfinder2),
        date = SessionFactory.defaultDate.plusSeconds(day * 86_400L), sessionNumber = day,
        productID = "sample-box"
    )

    @Test
    fun whoCanPlayListsTheHalvesApart() {
        val upper = session("$box - Upper Dungeon", day = 1)
        val entries = AdventureCatalog(listOf(upper, session("$box - Lower Dungeon", day = 2))).entries
        assertEquals(2, entries.size)
        val lower = assertNotNull(entries.firstOrNull { it.title.endsWith("Lower Dungeon") })
        assertFalse(lower.matches(upper))
    }
}
