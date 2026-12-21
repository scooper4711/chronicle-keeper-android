package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.sheets.NumberedSessions
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.DocumentFileName
import java.io.File

// The chronicle sheets' PDFs (R1.8): attaching and removing them, and finding them in the library.

/** Starts keeping chronicle PDFs, and finds the ones already in the library. */
fun CharacterStore.useChronicleLibrary(library: ChronicleLibrary) {
    mutableChronicleLibrary.value = library
    locateChronicleFiles()
}

/**
 * Attaches a PDF to one session as its chronicle sheet, replacing any it already had. False when it couldn't
 * be saved, which shows as an error.
 */
fun CharacterStore.attachChronicle(data: ByteArray, session: PlayedSession, characterNumber: String): Boolean {
    val library = chronicleLibrary.value ?: return false
    val file = library.file(characterNumber, session)
    // This call's own outcome: an error left from an earlier failure mustn't stop the sheet showing.
    if (attempt { library.save(data, file) } == null) return false
    // A sheet filed elsewhere that it replaces: by name, as 1.0.0 did, or still in the pending folder.
    val replaced = chronicleFiles.value[session.id]
    if (replaced != null && replaced != file) attempt { library.remove(replaced) }
    mutableChronicleFiles.value = chronicleFiles.value + (session.id to file)
    return true
}

/** Removes a session's chronicle PDF, and what was read from it. */
fun CharacterStore.removeChronicle(session: PlayedSession, characterNumber: String) {
    val library = chronicleLibrary.value ?: return
    val file = chronicleFiles.value[session.id] ?: library.file(characterNumber, session)
    if (attempt { library.remove(file) } == null) return
    mutableChronicleFiles.value = chronicleFiles.value - session.id
    forgetReading(session, characterNumber)
}

/**
 * Finds each session's sheet, and gives every sheet added ahead of its report to the session paizo.com now
 * lists for it (R1.15). Runs after loading, after a refresh and when the library is known; the app also runs it
 * when it comes back to the front (#19).
 */
fun CharacterStore.locateChronicleFiles() {
    if (chronicleLibrary.value == null) return
    mutableCharacterSheetFiles.value = locatedCharacterSheets()
    mutableChronicleFiles.value = locatedFiles()
    if (!adoptReportedSheets()) return
    mutableChronicleFiles.value = locatedFiles()
}

/**
 * Each session's sheet in the library, by the session's ID. A sheet that isn't where it goes is moved there:
 * one 1.0.0 filed by the character's name, and one that waited in the pending folder for its session.
 */
internal fun CharacterStore.locatedFiles(): Map<String, File> {
    val library = chronicleLibrary.value ?: return emptyMap()
    val characters = roster.value.characters
    val readings = LinkedHashMap<String, Set<String>>()
    for (record in characters) {
        // The first character of a folder's name wins, as the Swift's `uniquingKeysWith` keeps the first.
        readings.putIfAbsent(DocumentFileName.of(record.id), record.settings.wealth.sheetReadings.keys)
    }
    val finder = SheetFileFinder(library, library.namedFiles(), library.filedSheets(), readings)
    finder.readsSettings = canSaveSettings.value
    val files = LinkedHashMap<String, File>()
    for (record in characters) {
        for (session in record.sessions.map { it.session }) {
            // Assigning nil in the Swift removes the key.
            val found = finder.file(session, record)
            if (found != null) files[session.id] = found else files.remove(session.id)
        }
    }
    return files
}

/** Finds one session's sheet in the library. */
private class SheetFileFinder(
    val library: ChronicleLibrary,
    /** The sheets 1.0.0 filed by character name, by session key. */
    val namedFiles: Map<String, File>,
    /** The sheets filed by character number, by file name (`ChronicleLibrary.filedSheets`). */
    val filedSheets: Map<String, List<File>>,
    /**
     * The keys each character folder's character has a reading for, by the folder's name: synced data, which
     * every device agrees on, where the roster may be older on one of them.
     */
    val readings: Map<String, Set<String>>
) {
    fun file(session: PlayedSession, record: CharacterRecord): File? {
        val file = library.file(record.id, session)
        if (library.hasFile(file)) return file
        namedFiles[session.keyWithinCharacter]?.let { return library.moveNamedFile(it, file) }
        val reading = record.settings.wealth.sheetReadings[session.keyWithinCharacter]
        val pending = reading?.pendingFile?.let { library.pendingSheet(it) }
        if (pending != null && library.hasFile(pending)) return library.adopt(pending, file)
        val found = movedFile(session, record) ?: fileReadAsZero(session, record)
        return found?.let { library.adopt(it, file) }
    }

    /** The sessions each character's roster names clearly by its key at 0 (`NumberedSessions.readAsZero`), by ID. */
    private val clearAtZero = HashMap<String, Set<String>>()

    /** Whether the user's settings were read: when not, nobody knows what is kept under "event#0". */
    var readsSettings = true

    /**
     * The sheet of a session whose long number read as 0 in 0.1.2 and earlier, filed as "event#0" in its own
     * character's folder (Apple #116). The Swift's rule: its reading moved to the session's key
     * (`followMovedSessions`). Android's own rule beside it, a deliberate difference: the roster alone names the
     * session (no session listed at "event#0" any more, exactly one of 1,000 or more in that event). On Android a
     * PDF can be kept with no reading: Keep saves the PDF, then the reading (`ChronicleScreen.keep`), so settings
     * that can't be saved, or a stop between the two, leave the PDF alone, and no reading moves for the Swift's rule
     * to see. Either way a reading still under "event#0" keeps its PDF beside it, and nothing moves while the
     * settings can't be read.
     */
    private fun fileReadAsZero(session: PlayedSession, record: CharacterRecord): File? {
        val old = session.keyReadAsZero ?: return null
        if (!readsSettings) return null
        val readings = record.settings.wealth.sheetReadings
        if (readings[old] != null) return null
        val isNamed = readings[session.keyWithinCharacter] != null || session.id in clearAtZero.getOrPut(record.id) {
            NumberedSessions.readAsZero(record).map { it.session.id }.toSet()
        }
        if (!isNamed) return null
        val folder = DocumentFileName.of(record.id)
        return filedSheets[DocumentFileName.of(old)]?.firstOrNull { it.parentFile?.name == folder }
    }

    /**
     * The sheet of a session paizo.com moved here from another character (#55). Its reading came along
     * (`followMovedSessions`), so the PDF follows the reading: filed under the session's key in the folder of a
     * character that has no reading for it. One player has one character in a session.
     */
    private fun movedFile(session: PlayedSession, record: CharacterRecord): File? {
        val key = session.keyWithinCharacter
        if (!session.isReported || record.settings.wealth.sheetReadings[key] == null) return null
        return filedSheets[DocumentFileName.of(key)]?.firstOrNull { file ->
            val folder = file.parentFile?.name.orEmpty()
            readings[folder]?.contains(key) != true
        }
    }
}
