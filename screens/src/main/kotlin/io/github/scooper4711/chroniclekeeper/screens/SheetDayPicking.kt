package io.github.scooper4711.chroniclekeeper.screens

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The day played between the confirmation's date picker and the sheet (`SheetFields`' `DatePicker`). Material's
 * picker counts a day as its midnight in UTC; the sheet keeps the day at noon where the user is
 * (`SheetDay.localDate`). Days after today can't be chosen, as in the Swift (`in: ...Date()`).
 */
class SheetDayPicking(private val zone: ZoneId = ZoneId.systemDefault(), private val today: () -> LocalDate) {
    /** The picker's selection for a day the sheet holds. */
    fun pickerMillis(day: Instant): Long =
        day.atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** The day the sheet keeps for the picker's selection: noon where the user is. */
    fun dayOf(pickerMillis: Long): Instant = localDateOf(pickerMillis).atTime(NOON, 0).atZone(zone).toInstant()

    /** Whether the picker offers the day: today and earlier. */
    fun isSelectable(pickerMillis: Long): Boolean = !localDateOf(pickerMillis).isAfter(today())

    /** Whether the picker offers the year: up to this one. */
    fun isSelectableYear(year: Int): Boolean = year <= today().year

    private fun localDateOf(pickerMillis: Long): LocalDate =
        Instant.ofEpochMilli(pickerMillis).atZone(ZoneOffset.UTC).toLocalDate()

    private companion object {
        const val NOON = 12
    }
}
