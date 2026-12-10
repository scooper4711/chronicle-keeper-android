package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.PortraitEditor
import io.github.scooper4711.chroniclekeeper.record.store.attachCharacterSheet
import io.github.scooper4711.chroniclekeeper.record.store.removeCharacterSheet
import io.github.scooper4711.chroniclekeeper.record.store.useCharacterSheetLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/**
 * The selected character's page (`CharacterDetailView`) and what the user does on it: the portrait, the settings
 * form, the character sheet's row and a session's track. Every change goes through the store, in its lane, as the
 * other screens' do.
 *
 * `selection` is the browser's: the character whose number it holds is the page, once the store has the record.
 */
class CharacterPageScreen internal constructor(
    private val session: SessionLane,
    selection: Flow<String?>,
    private val portraits: PortraitStore
) {
    private val mutablePage = MutableStateFlow<CharacterPageState?>(null)

    /** The page of the selected character; null while none is selected or the store has no such record. */
    val page: StateFlow<CharacterPageState?> = mutablePage.asStateFlow()

    private val mutablePending = MutableStateFlow<PendingSheetChange?>(null)

    /** The change to the sheet file that waits for the user's yes (`CharacterSheetChange`); null for none. */
    val pending: StateFlow<PendingSheetChange?> = mutablePending.asStateFlow()

    private val notes = MutableSharedFlow<NotesInput>(extraBufferCapacity = NOTES_BUFFER)

    init {
        session.show(mutablePage) { made -> made.store.followLatest { pageOf(it, selection) } }
        session.act { made ->
            NotesSaver(NotesSaver.QUIET_MILLIS) { saveNotes(made.store.value, it) }.run(notes)
        }
    }

    // The settings form

    fun setStartingLevel(id: String, level: Int) = changeSettings(id) { it.copy(startingLevel = level) }

    fun setDefaultTrack(id: String, track: Track) = changeSettings(id) { it.copy(defaultTrack = track) }

    /** The notes as typed; they are saved when the user pauses (`NotesSaver`), from any thread. */
    fun editNotes(id: String, text: String) {
        notes.tryEmit(NotesInput.Edited(NotesEdit(id, text)))
    }

    /** Saves the notes that wait, as the page leaves the screen; from any thread. */
    fun flushNotes() {
        notes.tryEmit(NotesInput.Flush)
    }

    // The adventures table

    /**
     * The user chose a track for a session from its menu, or none (`null`: "Work It Out"). The correction is kept at
     * once; a session the store no longer has changes nothing.
     */
    fun setTrackOverride(characterId: String, sessionId: String, track: Track?) = session.act { made ->
        val store = made.store.value
        val record = store.roster.value.characters.firstOrNull { it.id == characterId } ?: return@act
        val played = record.sessions.firstOrNull { it.id == sessionId }?.session ?: return@act
        store.update(characterId) { settings ->
            val override = (settings.overrideFor(played) ?: SessionOverride()).copy(track = track)
            settings.withOverride(override, played)
        }
    }

    // The character sheet's row

    /** Makes a link the sheet when the character has no file; the link it has already changes nothing. */
    fun useSheetLink(id: String, link: String) = session.act { made ->
        val store = made.store.value
        // The field shows only while there is no file; one that came meanwhile is not replaced without asking.
        if (link == store.settings(id).characterSheetLink || store.characterSheetFiles.value[id] != null) return@act
        store.useCharacterSheetLink(link, id)
    }

    fun removeSheetLink(id: String) = changeSettings(id) { it.copy(characterSheetLink = "") }

    /** The user chose a file for the sheet: asks first when it would replace one, otherwise keeps it at once. */
    fun chooseSheetFile(id: String, name: String, data: ByteArray) = session.act { made ->
        val store = made.store.value
        if (CharacterSheetFile.Kind.of(name) == null) {
            store.reportFailure(PageFailure.NotASheet.error(name))
        } else {
            propose(store, id, SheetChange.Attach(name, data))
        }
    }

    /** The user asked to remove the sheet file: asks first. */
    fun proposeSheetRemoval(id: String) = session.act { made -> propose(made.store.value, id, SheetChange.Remove) }

    /** The user said yes to the change that waits. */
    fun confirm() = session.act { made ->
        val waiting = mutablePending.value ?: return@act
        mutablePending.value = null
        apply(made.store.value, waiting.characterId, waiting.change)
    }

    /** The user said no. */
    fun cancel() {
        mutablePending.value = null
    }

    // The portrait

    /** Keeps the PNG the app module scaled as the character's portrait, in place of the one it has. */
    fun savePortrait(id: String, png: ByteArray) = session.act { made ->
        PortraitEditor(id, made.store.value, portraits).save(png)
    }

    fun removePortrait(id: String) = session.act { made -> PortraitEditor(id, made.store.value, portraits).remove() }

    /** Shows what went wrong with a picture or a file the user picked, as a failed change shows. */
    fun reportFailure(failure: PageFailure, name: String = "") = session.act { made ->
        made.store.value.reportFailure(failure.error(name))
    }

    private fun pageOf(store: CharacterStore, selection: Flow<String?>): Flow<CharacterPageState?> =
        combine(store.roster, store.characterSheetFiles, selection) { roster, files, selected ->
            roster.characters.firstOrNull { it.id == selected }?.let { CharacterPageState.of(it, files[it.id]) }
        }

    private fun changeSettings(id: String, change: (CharacterSettings) -> CharacterSettings) =
        session.act { made -> made.store.value.update(id, change) }

    private fun saveNotes(store: CharacterStore, edit: NotesEdit) {
        if (store.settings(edit.characterId).notes == edit.text) return
        store.update(edit.characterId) { it.copy(notes = edit.text) }
    }

    /** A change that replaces or removes a file asks first; any other is made at once. */
    private fun propose(store: CharacterStore, id: String, change: SheetChange) {
        if (store.characterSheetFiles.value[id] == null) {
            apply(store, id, change)
        } else {
            mutablePending.value = PendingSheetChange(id, change)
        }
    }

    private fun apply(store: CharacterStore, id: String, change: SheetChange) {
        when (change) {
            is SheetChange.Attach -> store.attachCharacterSheet(change.data, change.name, id)
            SheetChange.Remove -> store.removeCharacterSheet(id)
        }
    }

    private companion object {
        const val NOTES_BUFFER = 64
    }
}
