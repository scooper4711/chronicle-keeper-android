package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.sheets.MovedSession
import io.github.scooper4711.chroniclekeeper.record.sheets.MovedSessions
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.wealth.SheetTransfer
import io.github.scooper4711.chroniclekeeper.record.wealth.file
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSession

// What the user kept for a session follows it when paizo.com moves it to another character (#55).

/**
 * Files the reading, gold, correction and Replay of each moved session under the character paizo.com now lists
 * it for, and points the purchases linked to its sheet there. A session that has a sheet there already keeps
 * it, and the old one stays where it was. Purchases stay in the old character's ledger, which lists them last
 * (R5.8). The PDF follows when the library is next looked through (`locatedFiles`).
 */
internal fun CharacterStore.followMovedSessions() {
    if (!canSaveSettings.value) return
    MovedSessions.find(roster.value.characters).forEach { follow(it) }
}

private fun CharacterStore.follow(moved: MovedSession) {
    val hasTwoSheets = settings(moved.from).wealth.sheetReadings[moved.key] != null &&
        settings(moved.to).wealth.sheetReadings[moved.key] != null
    if (hasTwoSheets) return
    var taken: SheetTransfer? = null
    update(moved.from) { settings ->
        val result = settings.takeSession(moved.key)
        taken = result.transfer
        result.settings
    }
    val transfer = taken ?: return
    update(moved.to) { it.file(transfer, moved.session) }
    relink(PendingSheetMatcher.Match(sheet = moved.session, from = moved.from, session = moved.session, to = moved.to))
}
