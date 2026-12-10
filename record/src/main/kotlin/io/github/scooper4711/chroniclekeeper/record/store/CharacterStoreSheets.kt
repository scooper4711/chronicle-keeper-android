package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading

// What was read from a session's chronicle sheet (R1.10 to R1.12). Only what the rest of the store calls is here so
// far; keeping a reading and its warnings come with the store's part two. Reading a PDF is left out (A2.2).

/** The reading kept for a session's sheet, if it has one. */
fun CharacterStore.sheetReading(session: PlayedSession, characterNumber: String): SheetReading? =
    settings(characterNumber).wealth.sheetReadings[session.keyWithinCharacter]

/** Forgets what was read from a sheet that was removed. The ledger's gold and the user's corrections stay. */
internal fun CharacterStore.forgetReading(session: PlayedSession, characterNumber: String) {
    if (sheetReading(session, characterNumber) == null) return
    update(characterNumber) {
        it.copy(wealth = it.wealth.copy(sheetReadings = it.wealth.sheetReadings - session.keyWithinCharacter))
    }
}
