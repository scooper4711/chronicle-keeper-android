package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.WholeRecord
import io.github.scooper4711.chroniclekeeper.record.store.accountAsRead
import io.github.scooper4711.chroniclekeeper.record.store.recordFiles
import io.github.scooper4711.chroniclekeeper.record.store.saveWholeRecord
import io.github.scooper4711.chroniclekeeper.record.store.savedRecord
import io.github.scooper4711.chroniclekeeper.recordimport.ImportAnswers
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFile
import io.github.scooper4711.chroniclekeeper.recordimport.ImportRecord
import io.github.scooper4711.chroniclekeeper.recordimport.ItemFinder
import io.github.scooper4711.chroniclekeeper.recordimport.RecordImport
import io.github.scooper4711.chroniclekeeper.recordimport.tracesBetween
import io.github.scooper4711.tabletopkit.files.StorageError
import java.io.File
import java.io.IOException
import java.time.Instant

/**
 * Writes imports into the player's record, finishes what was cut short, and takes imports back.
 *
 * The order of writing: byte copies of the record's files, read back and compared; the note of what will change; the
 * files; the note is marked as finished, and the copies go. Each step is on the disk before the next one starts, so a
 * stop at any point can be told at the next start.
 *
 * Every function is called on the store's lane (see `CharacterStore`) and none suspends: nothing can change the record
 * between the check of the preview and the save.
 */
@OptIn(WholeRecord::class)
class RecordImporter internal constructor(
    private val store: CharacterStore,
    notes: File,
    private val disk: ImportDisk
) {
    private class Kept(val place: ImportShelf.Place, val note: ImportNote)

    private val shelf = ImportShelf(notes, disk)

    /** `notes` is the folder for what can be taken back; a temporary one for a store with its record in memory. */
    constructor(store: CharacterStore, notes: File) : this(store, notes, DeviceDisk)

    fun plan(
        files: List<ImportFile>,
        items: ItemFinder,
        now: Instant,
        answers: ImportAnswers = ImportAnswers()
    ): ImportPlan {
        val account = store.accountAsRead
        val record = ImportRecord(
            account?.characters.orEmpty(), account?.sessions.orEmpty(), store.allSettings.value, items
        )
        return ImportPlan(files, answers, RecordImport.preview(files, record, now, answers), now)
    }

    /** Writes exactly what the plan's preview shows, or nothing. */
    fun write(plan: ImportPlan, items: ItemFinder): ImportNote {
        checkRecord()
        if (interrupted() != null) throw ImportFailure.EarlierInterrupted()
        // Made again from the record as it is now, and only that is written.
        val current = plan(plan.files, items, plan.now, plan.answers).preview
        if (current != plan.preview) throw ImportFailure.PreviewChanged()
        if (current.changes.isEmpty()) throw ImportFailure.NothingToWrite()
        val before = store.allSettings.value
        val changed = current.changes.associate {
            it.character to it.appliedTo(before[it.character] ?: CharacterSettings())
        }
        val after = before + changed
        val note = ImportNote.of(current.changes, tracesBetween(before, after), plan.now)
        write(note, after)
        finished().drop(ImportShelf.CAPACITY).forEach { it.place.remove() }
        return note
    }

    /** The player's finished imports, latest first. The first one can be taken back. */
    fun imports(): List<ImportNote> = finished().map { it.note }

    /**
     * What was cut short, until the player has it finished or taken back; asking changes nothing in the record. Call it
     * at the start of the app, before anything refreshes or saves: an import that hadn't written anything is forgotten
     * here, as the files tell.
     */
    fun interrupted(): InterruptedImport? {
        if (!store.canSaveSettings.value) return null
        shelf.places.filter(::hasWrittenNothing).forEach { it.remove() }
        return open()?.let { InterruptedImport(it.note, it.place.state == ImportShelf.State.TakingBack) }
    }

    /** Writes what is still missing of the import that was cut short, or puts back what taking it back had removed. */
    fun finishInterrupted(): ImportNote {
        checkRecord()
        val kept = open() ?: throw ImportFailure.NothingToFinish()
        val copies = copiesIn(kept.place.laterCopies)
        orNotSaved { copies.make() }
        save(Undoing(store, kept.note).finished(), copies)
        markFinished(kept.place, copies)
        return kept.note
    }

    fun takeBackInterrupted(): TakenBack {
        checkRecord()
        return takeBack(open() ?: throw ImportFailure.NothingToTakeBack())
    }

    /** Takes back the player's latest import, unless one was cut short, which comes first. */
    fun takeBackLatest(): TakenBack {
        checkRecord()
        if (interrupted() != null) throw ImportFailure.EarlierInterrupted()
        return takeBack(finished().firstOrNull() ?: throw ImportFailure.NothingToTakeBack())
    }

    private fun takeBack(kept: Kept): TakenBack {
        val state = kept.place.state ?: ImportShelf.State.Finished
        val copies = copiesIn(kept.place.laterCopies)
        orNotSaved {
            copies.make()
            kept.place.move(ImportShelf.State.TakingBack)
        }
        val result = Undoing(store, kept.note).takenBack()
        try {
            save(result.settings, copies)
        } catch (error: ImportFailure.NotSaved) {
            // When this fails too, the player is asked about it at the next start, and both answers are right.
            ignoringFailure { kept.place.move(state) }
            throw error
        }
        // While the record may not be on the disk yet, the note stays: taking back again then changes nothing.
        ignoringFailure {
            copies.syncRecord()
            kept.place.remove()
        }
        return result.taken
    }

    private fun write(note: ImportNote, after: Map<String, CharacterSettings>) {
        val place = shelf.makePlace()
        val copies = copiesIn(place.copies)
        try {
            orNotSaved {
                copies.make()
                place.start(note)
            }
            save(after, copies)
        } catch (error: ImportFailure.NotSaved) {
            place.remove()
            throw error
        }
        markFinished(place, copies)
    }

    /** When the mark fails, the import is asked about once more, and finishing it then changes nothing. */
    private fun markFinished(place: ImportShelf.Place, copies: FileCopies) = ignoringFailure {
        copies.syncRecord()
        place.move(ImportShelf.State.Finished)
    }

    /** Saves the whole record. When that fails, the files and what the app shows go back to what they were. */
    private fun save(settings: Map<String, CharacterSettings>, copies: FileCopies) {
        val reason = store.saveWholeRecord(settings) ?: return
        try {
            copies.putBack()
        } catch (_: IOException) {
            throw ImportFailure.PartlySaved(reason)
        } finally {
            store.load()
        }
        throw ImportFailure.NotSaved(reason)
    }

    private fun copiesIn(folder: File) = FileCopies(store.recordFiles, folder, disk)

    private fun orNotSaved(work: () -> Unit) = try {
        work()
    } catch (error: IOException) {
        throw ImportFailure.NotSaved(StorageError.describe("the record can't be copied first", error))
    }

    /** For a step whose failure leaves a note, which the next start asks about. */
    private fun ignoringFailure(work: () -> Unit) {
        try {
            work()
        } catch (_: IOException) {
            return
        }
    }

    /**
     * The notes of the player whose characters the app shows, latest first. Another player's, and a newer version's,
     * are neither offered nor removed.
     */
    private fun own(): List<Kept> {
        val players = store.accountAsRead?.characters.orEmpty().map { ImportNote.playerOf(it.number) }.toSet()
        return shelf.places.mapNotNull { place -> place.note?.let { Kept(place, it) } }
            .filter { it.note.player in players }
    }

    private fun finished(): List<Kept> = own().filter { it.place.state == ImportShelf.State.Finished }

    private fun open(): Kept? = own().firstOrNull { it.place.state != ImportShelf.State.Finished }

    /** Whether the app ended after the copies, or after the note and before the first file. */
    private fun hasWrittenNothing(place: ImportShelf.Place): Boolean = place.hasOnlyCopies ||
        place.state == ImportShelf.State.Importing && place.note != null && copiesIn(place.copies).areSameAsRecord

    private fun checkRecord() {
        if (!store.canSaveSettings.value) throw ImportFailure.RecordUnreadable()
        val saved = try {
            store.savedRecord()
        } catch (_: RepositoryError) {
            throw ImportFailure.RecordUnsaved()
        }
        if (saved != store.allSettings.value) throw ImportFailure.RecordUnsaved()
    }
}
