package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.reading
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Where the port's calendar is as lenient as the Swift's, and `completedUnreported`, which the Swift tests skip. */
class SheetDayTest {
    private val oslo = ZoneId.of("Europe/Oslo")

    @Test
    fun aDayWithOnePartMissingOrTooManyIsNoDay() {
        assertNull(SheetDay.date("2026-11"))
        assertNull(SheetDay.date("2026-11-21-1"))
        assertNull(SheetDay.date(""))
    }

    @Test
    fun partsThatAreNotWholeNumbersAreSkippedAsTheSwiftSkipsThem() {
        assertEquals(SheetDay.date("2026-11-21"), SheetDay.date("x-2026-11-21"))
        assertEquals(SheetDay.date("2026-11-21"), SheetDay.date("2026--11-21"))
        assertNull(SheetDay.date("2026-11-xx"))
        // Digits of other scripts are no numbers, as `Int(_:)` reads only ASCII ones.
        assertNull(SheetDay.date("2026-\u0661\u0661-21"))
    }

    @Test
    fun aDayWithoutPaddingIsRead() {
        assertEquals(SheetDay.date("2026-01-05"), SheetDay.date("2026-1-5"))
    }

    @Test
    fun aMonthOrDayOutOfRangeRollsOverLikeTheSwiftCalendar() {
        assertEquals(SheetDay.date("2027-01-01"), SheetDay.date("2026-13-01"))
        assertEquals(SheetDay.date("2026-12-01"), SheetDay.date("2026-11-31"))
        assertEquals(SheetDay.date("2025-12-31"), SheetDay.date("2026-01-00"))
        assertEquals(SheetDay.date("2025-12-01"), SheetDay.date("2026-00-01"))
    }

    @Test
    fun aYearJavaTimeCannotHoldIsNoDay() {
        assertNull(SheetDay.date("2000000000-01-01"))
        assertNull(SheetDay.date("999999999-13-01"))
    }

    @Test
    fun theLocalNoonStaysTheSameDayInTheZoneItWasMadeIn() {
        val noon = assertNotNull(SheetDay.localDate("2026-03-29", oslo))
        assertEquals(Instant.parse("2026-03-29T10:00:00Z"), noon)
        assertEquals("2026-03-29", SheetDay.text(noon, oslo))
    }

    @Test
    fun theDayIsWrittenWithZeroPadding() {
        assertEquals("0987-06-05", SheetDay.text(Instant.parse("0987-06-05T12:00:00Z"), ZoneId.of("UTC")))
    }

    @Test
    fun aSheetCompletedForTheFirstTimeGetsWholeSecondsAndTodayAsItsDay() {
        val now = Instant.parse("2026-11-21T22:30:15.987654Z")
        val completed = SheetReading(code = "6-05").completedUnreported(null, now)
        assertEquals(Instant.parse("2026-11-21T22:30:15Z"), completed.addedAt)
        assertEquals(SheetDay.text(now), completed.playedOn)
    }

    @Test
    fun aMomentBeforeTheEpochRoundsTowardThePastAsRoundedDownDoes() {
        val completed = SheetReading().completedUnreported(null, Instant.ofEpochSecond(-5, 400_000_000))
        assertEquals(Instant.ofEpochSecond(-5), completed.addedAt)
    }

    @Test
    fun anEarlierReadingKeepsItsAddedDateAndItsDayAndTheDayChosenBeatsBoth() {
        val earlier = reading()
        val now = Instant.parse("2026-11-21T22:30:15Z")
        val kept = SheetReading(code = "6-05").completedUnreported(earlier, now)
        assertEquals(earlier.addedAt, kept.addedAt)
        assertEquals(earlier.playedOn, kept.playedOn)
        val chosen = SheetReading(code = "6-05", playedOn = "2026-07-04").completedUnreported(earlier, now)
        assertEquals("2026-07-04", chosen.playedOn)
    }

    @Test
    fun theLookedUpNameAndLevelsFollowTheReadingOnlyWhileTheNumberIsTheSame() {
        val earlier = reading { it.copy(title = "#6-05: Sample Ashes") }
        val same = SheetReading(code = "6-05").completedUnreported(earlier)
        assertEquals("#6-05: Sample Ashes", same.title)
        val other = SheetReading(code = "6-06", title = "kept").completedUnreported(earlier)
        assertEquals("kept", other.title)
        assertNull(SheetReading(code = "6-06").completedUnreported(earlier).title)
    }

    @Test
    fun twoSheetsAddedAtOneMomentAreListedWithTheGreaterIDFirst() {
        val record = UnreportedFactory.roster(mapOf("a" to reading(), "b" to reading(code = "6-06"))).characters[0]
        assertEquals(listOf("unreported/b", "unreported/a"), record.sessions.take(2).map { it.id })
    }

    @Test
    fun aSheetWithoutAnAddedMomentIsListedLast() {
        val old = reading(code = "6-06") { it.copy(addedAt = null, playedOn = null) }
        val settings = UnreportedFactory.settings(mapOf("z" to old, "a" to reading()))
        val sessions = UnreportedSessions(emptyList()).sessions(UnreportedFactory.summary(), settings)
        assertEquals(listOf("unreported/a", "unreported/z"), sessions.map { it.id })
    }
}
