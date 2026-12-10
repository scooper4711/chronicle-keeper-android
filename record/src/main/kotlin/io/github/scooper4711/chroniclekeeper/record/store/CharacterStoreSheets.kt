package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.completedUnreported
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetChecker
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading

// What was read from a session's chronicle sheet (R1.10 to R1.12): keeping the reading the user confirmed, and the
// warnings it raises. The Swift's `read`, which reads a sheet's PDF on the device, is left out: Android reads nothing
// from a sheet (requirement A2.2), and the reading kept is the one the user typed (`SheetReading.Source.Typed`).

/** The reading kept for a session's sheet, if it has one. */
fun CharacterStore.sheetReading(session: PlayedSession, characterNumber: String): SheetReading? =
    settings(characterNumber).wealth.sheetReadings[session.keyWithinCharacter]

/**
 * Keeps the reading the user confirmed (R1.11), in place of an earlier one, whose cleared warnings stay cleared. The
 * sheet's gold fills the ledger's field when that is empty, or still holds what the earlier reading put there; gold
 * the user typed is never replaced (R5.11). A sheet kept for a session paizo.com doesn't list yet is what makes that
 * session (R1.14).
 */
fun CharacterStore.keep(reading: SheetReading, session: PlayedSession, characterNumber: String) {
    val key = session.keyWithinCharacter
    update(characterNumber) { settings ->
        val earlier = settings.wealth.sheetReadings[key]
        var kept = reading.copy(
            clearedWarnings = reading.clearedWarnings + earlier?.clearedWarnings.orEmpty(),
            pendingFile = earlier?.pendingFile
        )
        if (!session.isReported) kept = kept.completedUnreported(earlier, clock.instant())
        var wealth = settings.wealth.copy(sheetReadings = settings.wealth.sheetReadings + (key to kept))
        val entered = wealth.earned[key]
        val funds = reading.funds
        if (funds != null && (entered == null || entered == earlier?.funds)) {
            wealth = wealth.copy(earned = wealth.earned + (key to funds))
        }
        settings.copy(wealth = wealth)
    }
    if (!session.isReported) unreportedSheetWasKept()
}

/** The warnings about a session's sheet that the user hasn't cleared (R1.12). */
fun CharacterStore.sheetWarnings(session: PlayedSession, record: CharacterRecord): List<SheetMismatch> {
    // Asked for every row of the adventures table, most of which have no reading.
    if (record.settings.wealth.sheetReadings[session.keyWithinCharacter] == null) return emptyList()
    return SheetChecker(record, roster.value).warnings(session)
}

/** Clears one warning about a session's sheet. It comes back when the sheet is read again with another value. */
fun CharacterStore.clearWarning(id: String, session: PlayedSession, characterNumber: String) {
    val key = session.keyWithinCharacter
    update(characterNumber) { settings ->
        // The Swift's optional chaining: settings without a reading for the sheet stay as they are.
        val reading = settings.wealth.sheetReadings[key] ?: return@update settings
        val cleared = reading.copy(clearedWarnings = reading.clearedWarnings + id)
        settings.copy(wealth = settings.wealth.copy(sheetReadings = settings.wealth.sheetReadings + (key to cleared)))
    }
}

/** Takes the sheet's gold or credits over what the user typed in the ledger (R5.11). */
fun CharacterStore.useSheetAmount(session: PlayedSession, characterNumber: String) {
    val funds = sheetReading(session, characterNumber)?.funds ?: return
    update(characterNumber) { settings ->
        settings.copy(
            wealth = settings.wealth.copy(earned = settings.wealth.earned + (session.keyWithinCharacter to funds))
        )
    }
}

/** Forgets what was read from a sheet that was removed. The ledger's gold and the user's corrections stay. */
internal fun CharacterStore.forgetReading(session: PlayedSession, characterNumber: String) {
    if (sheetReading(session, characterNumber) == null) return
    update(characterNumber) {
        it.copy(wealth = it.wealth.copy(sheetReadings = it.wealth.sheetReadings - session.keyWithinCharacter))
    }
}
