package io.github.scooper4711.chroniclekeeper.ui

import android.text.format.DateFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The user's own order for a date's parts, as Android knows it: the screens module and `record/` have no Android, so
 * they take a pattern or a formatter from here.
 */
object DatePatterns {
    /** "Nov 21" in the locale's order (`UnreportedText.caption`'s `dayPattern`); the Swift's is "MMM d". */
    fun monthAndDay(locale: Locale = Locale.getDefault()): String = DateFormat.getBestDateTimePattern(locale, "MMMd")

    /** "Dec 7, 2026" in the locale's order, in the user's time zone (`CharacterSheetText.caption`'s `day`). */
    fun abbreviatedDay(locale: Locale = Locale.getDefault()): DateTimeFormatter =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMd"), locale)
            .withZone(ZoneId.systemDefault())
}
