package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureTitle
import io.github.scooper4711.chroniclekeeper.record.roster.EventDates
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What `ProgressCalculator` and `DuplicateCredits` need of `EventDates` and `AdventureTitle`, ported early. */
class EventDatesAndTitleTest {
    private val day = SessionFactory.defaultDate
    private val undated = SessionFactory.session(date = null, eventCode = "9999", sessionNumber = 3)

    @Test
    fun noEventDatesKeepPaizosOwnDate() {
        assertEquals(SessionDate(day = day), EventDates().date(SessionFactory.session()))
        assertEquals(SessionDate(day = null), EventDates().date(undated))
    }

    @Test
    fun anUndatedSessionCountsOnTheLastDayOfItsEvent() {
        val dated = listOf(1L, 3L).map { daysLater ->
            SessionFactory.session(eventCode = "9999", date = day.plusSeconds(daysLater * 86_400))
        }
        val inferred = EventDates(dated + undated).date(undated)
        assertEquals(SessionDate(day = day.plusSeconds(3 * 86_400), isInferred = true), inferred)
    }

    @Test
    fun anEventLongerThanAConventionDatesNothingAndSessionsWithoutACodeShareNoEvent() {
        val weekly = listOf(0L, 30L).map { daysLater ->
            SessionFactory.session(eventCode = "9999", date = day.plusSeconds(daysLater * 86_400))
        }
        assertNull(EventDates(weekly + undated).date(undated).day)
        val codeless = SessionFactory.session(eventCode = "", date = day)
        assertNull(EventDates(listOf(codeless)).date(SessionFactory.session(eventCode = "", date = null)).day)
    }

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
}
