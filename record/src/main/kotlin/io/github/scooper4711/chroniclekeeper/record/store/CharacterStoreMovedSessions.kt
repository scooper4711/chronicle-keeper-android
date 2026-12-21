package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.sheets.MovedSession
import io.github.scooper4711.chroniclekeeper.record.sheets.MovedSessions
import io.github.scooper4711.chroniclekeeper.record.sheets.NumberedSession
import io.github.scooper4711.chroniclekeeper.record.sheets.NumberedSessions
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.sheets.filedUnderFullNumber
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.SheetTransfer
import io.github.scooper4711.chroniclekeeper.record.wealth.file
import io.github.scooper4711.chroniclekeeper.record.wealth.hasLink
import io.github.scooper4711.chroniclekeeper.record.wealth.relink
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSession

// What the user kept for a session follows it when paizo.com moves it to another character (#55), and when its long
// number, which read as 0 in 0.1.2 and earlier, is read in full (Apple #116).

/**
 * Files the reading, gold, correction and Replay of each moved session under the character paizo.com now lists
 * it for, and points the purchases linked to its sheet there. A session that has a sheet there already keeps
 * it, and the old one stays where it was. Purchases stay in the old character's ledger, which lists them last
 * (R5.8). The PDF follows when the library is next looked through (`locatedFiles`).
 *
 * Runs only after a fresh read of paizo.com (`readAndSave`), never at start-up: until then the saved account still
 * has the numbers that read as 0, so such a session is still listed at "event#0" and nothing may move.
 */
internal fun CharacterStore.followMovedSessions() {
    if (!canSaveSettings.value) return
    fileUnderFullNumbers()
    MovedSessions.find(roster.value.characters).forEach { follow(it) }
}

/** One character's move to a full number, and the link its sheet's purchases get. */
private class NumberedMove(val number: String, val numbered: NumberedSession, val link: AccessLink)

/**
 * Files what was kept under "event#0" under the session whose long number read as 0 in 0.1.2 and earlier, with the
 * purchases bought, sold or linked after it (`NumberedSessions`). The PDF follows when the library is next looked
 * through.
 *
 * Every character's change, its own move and the relinking of purchases on any character, is made in one
 * `updateAll`, so one `saveSettings` call. The Swift saves after each, and a stop between its own move and the
 * relinks leaves purchases linked to the "event#0" sheet, which nothing retries: the full key then holds data, so
 * the move never runs again. Keep it one call when porting a later Swift change.
 *
 * That one call is still two files (`FileCharacterRepository.saveSettings`): `wealth.json`, then `settings.json`,
 * each written atomically. A stop between the two leaves the ledger's half moved (the reading, gold, Replay,
 * purchases after it and relinked purchases, all under the full key) and the correction still under "event#0" and
 * "event#0#Name", where no session shows it. The move doesn't run again for it, since the full key holds data. This
 * order strands the smaller half, and the window is two renames; nothing more is done about it.
 */
private fun CharacterStore.fileUnderFullNumbers() {
    val moves = roster.value.characters.flatMap { record ->
        NumberedSessions.find(record).map { NumberedMove(record.id, it, AccessLink(it.session, record)) }
    }
    if (moves.isEmpty()) return
    updateAll { all -> moves.fold(all) { changed, move -> changed.filedUnder(move) } }
}

private fun Map<String, CharacterSettings>.filedUnder(move: NumberedMove): Map<String, CharacterSettings> {
    val own = this + (move.number to (this[move.number] ?: CharacterSettings()).filedUnderFullNumber(move.numbered))
    val old = AccessLink.chronicleID(characterNumber = move.number, sessionKey = move.numbered.from)
    return own.mapValues { (_, settings) ->
        if (settings.wealth.hasLink(old)) settings.copy(wealth = settings.wealth.relink(old, move.link)) else settings
    }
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
