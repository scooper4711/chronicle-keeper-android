package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.SheetTaken
import io.github.scooper4711.chroniclekeeper.record.wealth.adopt
import io.github.scooper4711.chroniclekeeper.record.wealth.file
import io.github.scooper4711.chroniclekeeper.record.wealth.hasLink
import io.github.scooper4711.chroniclekeeper.record.wealth.relink
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSheet
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive

// Chronicle sheets added before paizo.com lists their session (R1.14), and what happens when it does (R1.15).

/** Whether a session has a chronicle sheet: its PDF, or what was read from one. */
fun CharacterStore.hasSheet(session: PlayedSession, characterNumber: String): Boolean =
    chronicleFiles.value[session.id] != null || sheetReading(session, characterNumber) != null

/**
 * The character's reported sessions that have no chronicle sheet, newest first: where an unreported sheet can go
 * when the user would rather attach it than delete it.
 */
fun CharacterStore.sessionsWithoutSheet(record: CharacterRecord): List<SessionProgress> =
    record.sessions.filter { it.isReported && !hasSheet(it.session, record.id) }

/**
 * The session of another of the user's characters that an unreported sheet seems to be for: the same scenario number
 * and event code. Null when there is none, or the user chose to keep waiting.
 */
fun CharacterStore.sessionElsewhere(sheet: PlayedSession, record: CharacterRecord): PendingSheetMatcher.Match? {
    if (sheet.isReported) return null
    val cleared = record.settings.wealth.sheetReadings[sheet.keyWithinCharacter]?.clearedWarnings.orEmpty()
    return sheetMatcher().elsewhere.firstOrNull { match ->
        match.sheet.id == sheet.id && match.from == record.id && match.id !in cleared
    }
}

/** Files an unreported sheet under a reported session, of its own character or another, as the user chose. */
fun CharacterStore.attach(match: PendingSheetMatcher.Match) {
    if (!canSaveSettings.value) return
    file(match)
    mutableChronicleFiles.value = locatedFiles()
}

/**
 * Deletes an unreported sheet: its row, its PDF, what was read from it, its gold and its correction. The purchases
 * made after it stay, in the ledger's last group (R5.8).
 */
fun CharacterStore.deleteUnreportedSheet(sheet: PlayedSession, characterNumber: String) {
    if (sheet.isReported || !canSaveSettings.value) return
    val library = chronicleLibrary.value
    if (library != null) {
        val file = chronicleFiles.value[sheet.id] ?: library.file(characterNumber, sheet)
        if (attempt { library.remove(file) } == null) return
    }
    mutableChronicleFiles.value = chronicleFiles.value - sheet.id
    update(characterNumber) { it.takeSheet(sheet.keyWithinCharacter).settings }
}

/**
 * Gives each unreported sheet whose own character now has its session to that session (R1.15): the reading, the
 * gold, the correction, the purchases after it and the links to it. Only the user's data moves here; the PDF follows
 * when this device has it (`locatedFiles`). True when any sheet was adopted.
 */
internal fun CharacterStore.adoptReportedSheets(): Boolean {
    if (!canSaveSettings.value) return false
    val adoptions = sheetMatcher().adoptions
    adoptions.forEach { file(it) }
    return adoptions.isNotEmpty()
}

/**
 * What follows keeping an unreported sheet: it goes to its session when paizo.com already lists one, and its
 * adventure's name is looked up otherwise.
 */
internal fun CharacterStore.unreportedSheetWasKept() {
    if (adoptReportedSheets()) mutableChronicleFiles.value = locatedFiles()
    nameUnreportedSheets()
}

/** The Swift's computed `sheetMatcher`: made anew from the roster as it is at each call. */
private fun CharacterStore.sheetMatcher(): PendingSheetMatcher =
    PendingSheetMatcher(roster.value.characters) { number, session -> hasSheet(session, number) }

private fun CharacterStore.file(match: PendingSheetMatcher.Match) {
    val id = match.sheet.unreportedID ?: return
    val key = match.sheet.keyWithinCharacter
    val pendingFile = ChronicleLibrary.pendingFile(match.from, id)
    if (match.from == match.to) {
        // One save, as in `moveSheet`: a stop between the two would leave the purchases linked to the sheet's old
        // ID, and nothing comes back to it, since the sheet is no longer pending.
        val relinking = relinkingFor(match)
        updateAll { all ->
            val own = all[match.from] ?: CharacterSettings()
            val adopted = all + (match.from to own.adopt(key, match.session, pendingFile))
            relinking?.let { adopted.relinked(it) } ?: adopted
        }
        return
    }
    // The purchases made after it are the first character's own, and stay in that ledger.
    moveSheet(match) { settings ->
        val taken = settings.takeSheet(key)
        taken.copy(transfer = taken.transfer?.let { it.copy(reading = it.reading?.copy(pendingFile = pendingFile)) })
    }
}

/**
 * Takes what was kept for a sheet out of `match.from` (`take` gives the settings without it, and what it took),
 * files it under `match.to` and points the purchases linked to the sheet there (R5.10), in one `updateAll`, so one
 * save. The Swift saves after each step, and a stop after the first save loses what was taken: it is gone from the
 * old character, not yet filed under the new one, and nothing retries it (#100). Nothing is filed when `take` took
 * nothing. The two characters must differ: what is filed is made from `match.to`'s settings before the take.
 */
internal fun CharacterStore.moveSheet(match: PendingSheetMatcher.Match, take: (CharacterSettings) -> SheetTaken) {
    val relinking = relinkingFor(match)
    updateAll { all ->
        val taken = take(all[match.from] ?: CharacterSettings())
        val transfer = taken.transfer ?: return@updateAll all
        val filed = (all[match.to] ?: CharacterSettings()).file(transfer, match.session)
        val moved = all + (match.from to taken.settings) + (match.to to filed)
        relinking?.let { moved.relinked(it) } ?: moved
    }
}

/** The sheet's old link, the link its purchases get, and the characters whose purchases may hold it. */
private class Relinking(val old: String, val link: AccessLink, val characters: Set<String>)

/** Null when the character the sheet goes to isn't in the roster, as nothing can link to it then. */
private fun CharacterStore.relinkingFor(match: PendingSheetMatcher.Match): Relinking? {
    val characters = roster.value.characters
    val owner = characters.firstOrNull { it.id == match.to } ?: return null
    val old = AccessLink.chronicleID(match.from, match.sheet.keyWithinCharacter)
    return Relinking(old, AccessLink(match.session, owner), characters.map { it.id }.toSet())
}

private fun Map<String, CharacterSettings>.relinked(relinking: Relinking): Map<String, CharacterSettings> =
    mapValues { (number, settings) ->
        val wealth = settings.wealth
        if (number in relinking.characters && wealth.hasLink(relinking.old)) {
            settings.copy(wealth = wealth.relink(relinking.old, relinking.link))
        } else {
            settings
        }
    }

// The adventure's name

/** An unreported sheet whose adventure is known only by its number. */
private class UnnamedSheet(val characterNumber: String, val key: String, val code: String, val campaign: Campaign)

/**
 * Looks up, in the catalog covers come from, the name, levels and cover of each unreported sheet's adventure that is
 * known only by its number, one pass at a time. A sheet names its adventure on its title line, which isn't read;
 * paizo.com's own title takes over when the session is reported.
 *
 * The pass is a job of the store's, which signing out cancels. A lookup that fails is skipped, as the Swift's `try?`
 * does, a timeout inside the search included; only a cancellation of the pass itself ends it, and leaves
 * `namingPass` to whoever canceled it.
 */
internal fun CharacterStore.nameUnreportedSheets() {
    val finder = coverFinder ?: return
    if (namingPass != null) return
    val unnamed = unnamedSheets()
    if (unnamed.isEmpty()) return
    scope.launchKept({ namingPass = it }) {
        for (sheet in unnamed) {
            // The Swift's `for ... where !Task.isCancelled`: a canceled pass looks nothing more up.
            if (!isActive) continue
            val found = try {
                finder.adventure(sheet.code, sheet.campaign)
            } catch (error: Exception) {
                // Only a cancellation of this pass ends it; any other failure, a timeout's too, is skipped.
                currentCoroutineContext().ensureActive()
                null
            } ?: continue
            name(sheet, found)
        }
        // A pass that signing out canceled leaves the next one alone.
        if (isActive) namingPass = null
    }
}

/** Waits for the lookup under way, if there is one. */
internal suspend fun CharacterStore.waitForNames() {
    namingPass?.join()
}

private fun CharacterStore.unnamedSheets(): List<UnnamedSheet> =
    roster.value.characters.flatMap { record ->
        record.sessions.map { it.session }.mapNotNull { session ->
            val reading = record.settings.wealth.sheetReadings[session.keyWithinCharacter]
            val code = reading?.code
            // An adventure another session names needs no lookup.
            if (session.isReported || session.adventure.productID.isNotEmpty() || reading == null ||
                reading.title != null || code == null
            ) {
                null
            } else {
                UnnamedSheet(record.id, session.keyWithinCharacter, code, record.campaign)
            }
        }
    }

/** Keeps what the catalog says of a sheet's adventure, unless the sheet went or got another number meanwhile. */
private fun CharacterStore.name(sheet: UnnamedSheet, found: AdventureEntry) {
    if (settings(sheet.characterNumber).wealth.sheetReadings[sheet.key]?.code != sheet.code) return
    update(sheet.characterNumber) { settings ->
        // The Swift's optional chaining: settings without the reading stay as they are.
        val reading = settings.wealth.sheetReadings[sheet.key] ?: return@update settings
        val named = reading.copy(title = found.title, levels = found.levelRange)
        val readings = settings.wealth.sheetReadings + (sheet.key to named)
        settings.copy(wealth = settings.wealth.copy(sheetReadings = readings))
    }
    val cover = found.coverArt ?: return
    val account = snapshot ?: return
    if (account.covers[found.id] != null) return
    val covered = account.copy(covers = account.covers + (found.id to cover))
    snapshot = covered
    attempt { repository.saveSnapshot(covered) }
}
