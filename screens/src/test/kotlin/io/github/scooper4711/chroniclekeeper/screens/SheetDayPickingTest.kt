package io.github.scooper4711.chroniclekeeper.screens

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The day played as the date picker shows it and as the sheet keeps it. */
class SheetDayPickingTest {
    private val today = LocalDate.of(2026, 3, 14)

    @Test
    fun aDayKeptAtNoonShowsAsItsOwnDayEastAndWestOfGreenwich() {
        for (zone in listOf("Pacific/Auckland", "America/Los_Angeles", "UTC")) {
            val picking = SheetDayPicking(ZoneId.of(zone)) { today }
            val kept = LocalDate.of(2026, 3, 1).atTime(12, 0).atZone(ZoneId.of(zone)).toInstant()
            assertEquals(Instant.parse("2026-03-01T00:00:00Z").toEpochMilli(), picking.pickerMillis(kept), zone)
        }
    }

    @Test
    fun aPickedDayIsKeptAtNoonWhereTheUserIs() {
        val zone = ZoneId.of("Europe/Oslo")
        val picking = SheetDayPicking(zone) { today }
        val day = picking.dayOf(Instant.parse("2026-03-01T00:00:00Z").toEpochMilli())
        assertEquals(LocalDate.of(2026, 3, 1).atTime(12, 0).atZone(zone).toInstant(), day)
        assertEquals(Instant.parse("2026-03-01T00:00:00Z").toEpochMilli(), picking.pickerMillis(day))
    }

    @Test
    fun todayAndEarlierCanBeChosenButNotTomorrow() {
        val picking = SheetDayPicking(ZoneId.of("UTC")) { today }
        assertTrue(picking.isSelectable(Instant.parse("2026-03-14T00:00:00Z").toEpochMilli()))
        assertTrue(picking.isSelectable(Instant.parse("2019-08-01T00:00:00Z").toEpochMilli()))
        assertFalse(picking.isSelectable(Instant.parse("2026-03-15T00:00:00Z").toEpochMilli()))
        assertTrue(picking.isSelectableYear(2026))
        assertFalse(picking.isSelectableYear(2027))
    }
}
