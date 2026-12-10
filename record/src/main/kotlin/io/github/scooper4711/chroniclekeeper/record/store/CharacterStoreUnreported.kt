package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.hasLink
import io.github.scooper4711.chroniclekeeper.record.wealth.relink

// Chronicle sheets added before paizo.com lists their session (R1.14), and what happens when it does (R1.15).
// Only what the rest of the store calls is here so far; the rest of the Swift file comes with the unreported sheets.

/**
 * Gives each unreported sheet whose own character now has its session to that session (R1.15), and says whether
 * any sheet was adopted. Does nothing yet and says false: it comes with the unreported sheets, the store's part two.
 */
internal fun CharacterStore.adoptReportedSheets(): Boolean = false

/**
 * Looks up, in the catalog covers come from, the name, levels and cover of each unreported sheet's adventure that is
 * known only by its number, one pass at a time. Does nothing yet: it comes with the unreported sheets, the store's
 * part two.
 */
internal fun CharacterStore.nameUnreportedSheets() {
    // Comes with the unreported sheets (part two of the store).
}

/** Points every purchase linked to the sheet, on any character, at the session it now belongs to (R5.10). */
internal fun CharacterStore.relink(match: PendingSheetMatcher.Match) {
    val owner = roster.value.characters.firstOrNull { it.id == match.to } ?: return
    val old = AccessLink.chronicleID(match.from, match.sheet.keyWithinCharacter)
    val link = AccessLink(match.session, owner)
    for (record in roster.value.characters.filter { it.settings.wealth.hasLink(old) }) {
        update(record.id) { it.copy(wealth = it.wealth.relink(old, link)) }
    }
}
