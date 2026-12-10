package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * How days are written, in the user's locale and time zone: `record/` and this module have no Android, so the app
 * module gives the locale's own order (`DatePatterns`) and the tests the plain ones.
 */
class DayFormats(
    /** "Sep 26, 2024" (`formatted(date: .abbreviated, time: .omitted)`). */
    val abbreviated: DateTimeFormatter,
    /** "Nov 21", as a pattern (`UnreportedText.caption`'s `dayPattern`). */
    val monthAndDayPattern: String = UnreportedText.DEFAULT_DAY_PATTERN
) {
    companion object {
        /** The formats Java knows without Android, for tests and as a default. */
        fun standard(locale: Locale = Locale.getDefault(), zone: ZoneId = ZoneId.systemDefault()) =
            DayFormats(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(zone))
    }
}
