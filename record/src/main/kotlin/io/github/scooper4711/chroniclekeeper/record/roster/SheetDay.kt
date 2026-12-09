package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * A calendar day as a chronicle sheet has it. It is kept as text ("2026-11-21"), so the day the user chose stays
 * that day on a device in another time zone.
 *
 * Like the Swift's calendar, reading is lenient about the numbers: "2026-13-01" is January 2027 and "2026-1-5"
 * is read. Parts that aren't whole numbers are skipped, as `compactMap` does, and three must remain.
 */
object SheetDay {
    private val paizoZone: ZoneId = ZoneId.of("America/Los_Angeles")

    /** The day a moment falls on where the user is, or in the zone given. */
    fun text(of: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
        val day = of.atZone(zone).toLocalDate()
        return String.format(Locale.ROOT, "%04d-%02d-%02d", day.year, day.monthValue, day.dayOfMonth)
    }

    /**
     * The day as paizo.com dates a session played on it: midnight on the United States' west coast. A sheet and a
     * session of one day then sort as the same day.
     */
    fun date(of: String): Instant? = moment(of, paizoZone, hour = 0)

    /** The day where the user is (or in the zone given), at noon, for a date picker. */
    fun localDate(of: String, zone: ZoneId = ZoneId.systemDefault()): Instant? = moment(of, zone, hour = 12)

    private fun moment(text: String, zone: ZoneId, hour: Int): Instant? {
        val parts = text.split("-").filter { it.isNotEmpty() }.mapNotNull(PageText::integer)
        if (parts.size != 3) return null
        return try {
            LocalDate.of(parts[0], 1, 1).plusMonths(parts[1] - 1L).plusDays(parts[2] - 1L)
                .atTime(hour, 0).atZone(zone).toInstant()
        } catch (failure: DateTimeException) {
            // A year outside what java.time holds; Swift's calendar would give some date, and there is none to match.
            null
        } catch (failure: ArithmeticException) {
            null
        }
    }
}
