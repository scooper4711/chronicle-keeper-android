package io.github.scooper4711.chroniclekeeper.record.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What `DuplicateCredits` needs of `AdventureTitle`, ported early. */
class AdventureTitleTest {
    @Test
    fun titlesNameOneAdventureWhenTheirWordsAreTheSameOrOneInsideTheOther() {
        assertTrue(
            AdventureTitle.isSameName(
                "Intro to the Year of Sample\u2019s Spark", "#7-01: Intro: Year of Sample's Spark"
            )
        )
        assertTrue(
            AdventureTitle.isSameName("Adventure: Battle for Sample Port", "Free RPG Day: Battle for Sample Port")
        )
        assertFalse(AdventureTitle.isSameName("Abduction", "Abduction of the Sample Heirs"))
        assertFalse(AdventureTitle.isSameName("", "Sample"))
    }

    @Test
    fun aTitleFoldsAccentsAndLeavesOutTheEventItWasPlayedAt() {
        val title = "The Caf\u00E9 du Chat - [Sample Con 2024] PFS #2-00: Caf\u00E9"
        assertEquals("cafeduchat", AdventureTitle.nameKey(title))
    }

    @Test
    fun anEventSetOffByNonBreakingSpacesIsLeftOutToo() {
        val title = "Sample Scenario\u00A0-\u00A0[Sample Con 2024]"
        assertEquals("Sample Scenario", AdventureTitle.withoutEvent(title))
    }

    // The two parameterized tests of the Swift `RosterAndFinderTests`, which need only `AdventureTitle`.

    @Test
    fun oneAdventureGoesByDifferentTitles() {
        val cases = listOf(
            "Intro to the Year of Sample\u2019s Spark\u2014Enough is Enough" to
                "#7-01: Intro: Year of Sample's Spark\u2014Enough is Enough",
            "Intro #2: Sample Purpose" to "Intro #2: Sample Purpose",
            "Starfinder Free RPG Day: Battle for Sample Port" to "Adventure: Battle for Sample Port",
            "Pathfinder Society Scenario #3: Murder on the Sample Caravan" to "#0-03: Murder on the Sample Caravan"
        )
        for ((played, published) in cases) {
            assertTrue(AdventureTitle.isSameName(played, published), "$played / $published")
        }
    }

    @Test
    fun differentAdventuresStayApart() {
        val cases = listOf(
            "Intro: Year of Sample Wonder" to "#6-01: Intro: Year of Sample Influence",
            "The Great Abduction of Sample Port" to "#1-09: Abduction",
            "Intro #1: The Sample Confirmation" to "Intro #2: Sample Purpose",
            "#6-04" to "#6-05"
        )
        for ((first, second) in cases) {
            assertFalse(AdventureTitle.isSameName(first, second), "$first / $second")
        }
    }
}
