package io.github.scooper4711.chroniclekeeper.record.progress

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** The day in `UnreportedText.caption` takes the pattern the app module gives, and the Swift's by default. */
class UnreportedCaptionPatternTest {
    private val added = Instant.parse("2026-11-21T12:00:00Z")

    @Test
    fun aPassedPatternShapesTheDay() {
        val pattern = "d MMM"
        val day = DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).withZone(ZoneId.systemDefault())
            .format(added)
        assertEquals("Not reported yet \u00B7 added $day", UnreportedText.caption(added, pattern))
    }

    @Test
    fun theDefaultPatternIsTheSwiftsMonthThenDay() {
        assertEquals("MMM d", UnreportedText.DEFAULT_DAY_PATTERN)
        assertEquals(UnreportedText.caption(added, "MMM d"), UnreportedText.caption(added))
    }

    @Test
    fun noPatternIsNeededForASheetWithoutADay() {
        assertEquals("Not reported yet", UnreportedText.caption(null, "d MMM"))
    }
}
