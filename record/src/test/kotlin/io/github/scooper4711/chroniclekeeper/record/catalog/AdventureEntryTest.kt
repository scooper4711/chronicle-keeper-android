package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tests of this port's own for the entry, the catalog and the order, beyond the Swift suites'. */
class AdventureEntryTest {
    @Test
    fun anEntryFromASessionKnowsItsProductCodeKindAndLevels() {
        val entry = SessionFactory.session().adventureEntry
        assertEquals("product #6-04: Sample Scenario 4", entry.productID)
        assertEquals("6-04", entry.code)
        assertEquals(AdventureKind.Scenario, entry.kind)
        assertEquals(LevelRange(1, 4), entry.levelRange)
        assertFalse(entry.isRepeatable)
        assertNull(entry.coverArt)
        assertEquals("PFS2|6-04", entry.id)
    }

    @Test
    fun anEntryWithoutACodeIsIdentifiedByItsName() {
        val entry = Covers.played("Intro to the Year of Sample\u2019s Spark")
        assertEquals("", entry.code)
        assertEquals("PFS2|yearofsamplesspark", entry.id)
    }

    @Test
    fun aPublishedAdventureIsRepeatableByItsKindOrByWhatTheCatalogSays() {
        val bounty = AdventureEntry.published(PublishedAdventure(Campaign.Pathfinder2, "Bounty #3: Sample Bounty"))
        val tagged = AdventureEntry.published(
            PublishedAdventure(Campaign.Pathfinder2, "#6-04: Sample Scenario 4", isRepeatable = true)
        )
        val plain = AdventureEntry.published(PublishedAdventure(Campaign.Pathfinder2, "#6-04: Sample Scenario 4"))
        assertTrue(bounty.isRepeatable)
        assertTrue(tagged.isRepeatable)
        assertFalse(plain.isRepeatable)
        assertEquals("", plain.productID)
    }

    @Test
    fun anEntryWithTheCoverFoundIsAnotherEntryOfTheSameAdventure() {
        val entry = SessionFactory.session().adventureEntry
        val covered = entry.withCoverArt("https://example.com/c.jpg")
        assertEquals("https://example.com/c.jpg", covered.coverArt)
        assertTrue(entry.isSameAdventure(covered))
        assertNull(entry.coverArt)
    }

    @Test
    fun twoAdventuresAreOneByCodeWhenBothHaveOneAndByNameWhenEitherHasNone() {
        val numbered = Covers.played("#7-01: Intro: Year of Sample Wonder")
        val unnumbered = Covers.played("Intro: Year of Sample Wonder")
        val other = Covers.played("#7-02: Intro: Year of Sample Wonder")
        assertTrue(numbered.isSameAdventure(unnumbered))
        assertFalse(numbered.isSameAdventure(other))
        val elsewhere = Covers.played("#7-01: Intro: Year of Sample Wonder", Campaign.Starfinder2)
        assertFalse(numbered.isSameAdventure(elsewhere))
        assertFalse(Covers.played("").isSameAdventure(Covers.played("")))
    }

    @Test
    fun aSearchIgnoresCaseAndTheSpacesAroundTheText() {
        val catalog = AdventureCatalog(listOf(SessionFactory.session(title = "#6-04: Sample Scenario 4")))
        assertEquals(1, catalog.search("  SAMPLE ").size)
        assertEquals(1, catalog.search("6-04", Campaign.Pathfinder2).size)
        assertEquals(0, catalog.search("6-04", Campaign.Starfinder2).size)
        assertEquals(0, catalog.search("nothing like it").size)
    }

    @Test
    fun titlesAreOrderedByNumberAndWithoutRegardToCase() {
        val ordered = listOf("#6-4: A", "#6-04: B", "#6-10: A", "#6-010: B", "Apple", "apple pie", "Banana", "banana")
        for (index in 0 until ordered.size - 1) {
            val order = StandardOrder.compare(ordered[index], ordered[index + 1])
            assertTrue(order <= 0, "${ordered[index]} before ${ordered[index + 1]}: $order")
        }
        assertTrue(StandardOrder.compare("Bounty #9", "Bounty #10") < 0)
        assertTrue(StandardOrder.compare("Zed", "\u00C9clair") > 0)
        assertEquals(0, StandardOrder.compare("same 7", "SAME 007"))
        assertTrue(StandardOrder.compare("a", "a 1") < 0)
        assertTrue(StandardOrder.compare("1", "a") < 0)
    }
}
