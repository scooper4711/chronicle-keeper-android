package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.PortraitEditor
import io.github.scooper4711.chroniclekeeper.record.store.attachCharacterSheet
import io.github.scooper4711.chroniclekeeper.record.store.removeCharacterSheet
import io.github.scooper4711.chroniclekeeper.record.store.removeReplay
import io.github.scooper4711.chroniclekeeper.record.store.useCharacterSheetLink
import io.github.scooper4711.chroniclekeeper.record.store.useReplay
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkIndex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * The selected character's page (`CharacterDetailView`) and what the user does on it: the portrait, the settings
 * form, the character sheet's row, a session's track and its own page. Every change goes through the store, in its
 * lane, as the other screens' do.
 *
 * `selection` is the browser's: the character whose number it holds is the page, once the store has the record.
 */
class CharacterPageScreen internal constructor(
    private val session: SessionLane,
    selection: Flow<String?>,
    private val portraits: PortraitPlaces
) {
    private val mutablePage = MutableStateFlow<CharacterPageState?>(null)

    /** The ledger's editor and every change to the ledger. */
    val ledger = LedgerScreen(session)

    /** The confirmation of a session's chronicle sheet and every change to the sheet. */
    val chronicle = ChronicleScreen(session)

    /** The page of the selected character; null while none is selected or the store has no such record. */
    val page: StateFlow<CharacterPageState?> = mutablePage.asStateFlow()

    private val mutablePending = MutableStateFlow<PendingSheetChange?>(null)

    /** The change to the sheet file that waits for the user's yes (`CharacterSheetChange`); null for none. */
    val pending: StateFlow<PendingSheetChange?> = mutablePending.asStateFlow()

    /** The session whose page replaces the character's (see `openSession`); null for none. */
    private val openSession = MutableStateFlow<OpenSession?>(null)

    private val mutableSessionPage = MutableStateFlow<SessionPageState?>(null)

    /**
     * The open session's page, followed as the store changes, so a changed track or a refresh shows at once; null
     * while the character's own page shows. It is the screen's, so it outlives a rotation; the end of the process
     * ends it, and the character's page comes back (the activity keeps the character only).
     */
    val sessionPage: StateFlow<SessionPageState?> = mutableSessionPage.asStateFlow()

    private val notes = MutableSharedFlow<NotesInput>(extraBufferCapacity = NOTES_BUFFER)

    init {
        session.show(mutablePage) { made -> made.store.followLatest { pageOf(it, selection) } }
        session.show(mutableSessionPage) { made -> made.store.followLatest { sessionPageOf(it, selection) } }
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

    // The session's page

    /**
     * Opens the page of a session of the selected character, in place of the character's page; none is open for a
     * session while no character is shown. From any thread.
     */
    fun openSession(sessionId: String) {
        val characterId = mutablePage.value?.id ?: return
        openSession.value = OpenSession(characterId, sessionId)
    }

    /** Back to the character's page. */
    fun closeSession() {
        openSession.value = null
    }

    /** "Mark Replay Used": a Replay covers this repeat, which then counts normally. */
    fun useReplay(characterId: String, sessionId: String) = session.act { made ->
        val store = made.store.value
        playedSession(store, characterId, sessionId)?.let { store.useReplay(it, characterId) }
    }

    /** "Remove Replay": the repeat counts for nothing again. */
    fun removeReplay(characterId: String, sessionId: String) = session.act { made ->
        val store = made.store.value
        playedSession(store, characterId, sessionId)?.let { store.removeReplay(it, characterId) }
    }

    // The adventures table

    /**
     * The user chose a track for a session from its menu, or none (`null`: "Work It Out"). The correction is kept at
     * once; a session the store no longer has changes nothing.
     */
    fun setTrackOverride(characterId: String, sessionId: String, track: Track?) = session.act { made ->
        val store = made.store.value
        val played = playedSession(store, characterId, sessionId) ?: return@act
        store.update(characterId) { settings ->
            val override = (settings.overrideFor(played) ?: SessionOverride()).copy(track = track)
            settings.withOverride(override, played)
        }
    }

    /**
     * The user chose who played a session (R2.13): a pregen of a level, or the character itself (`null`). Kept at
     * once; a session the store no longer has changes nothing.
     */
    fun setPregenLevel(characterId: String, sessionId: String, level: Int?) = session.act { made ->
        val store = made.store.value
        val played = playedSession(store, characterId, sessionId) ?: return@act
        val key = played.keyWithinCharacter
        store.update(characterId) { settings ->
            val levels = settings.wealth.pregenLevels
            val changed = if (level == null) levels - key else levels + (key to level)
            settings.copy(wealth = settings.wealth.copy(pregenLevels = changed))
        }
    }

    // The character sheet's row

    /** Makes a link the sheet when the character has no file; the link it has already changes nothing. */
    fun useSheetLink(id: String, link: String) = actOn(id) { store ->
        // The field shows only while there is no file; one that came meanwhile is not replaced without asking.
        if (link == store.settings(id).characterSheetLink || store.characterSheetFiles.value[id] != null) return@actOn
        store.useCharacterSheetLink(link, id)
    }

    fun removeSheetLink(id: String) = changeSettings(id) { it.copy(characterSheetLink = "") }

    /** The user chose a file for the sheet: asks first when it would replace one, otherwise keeps it at once. */
    fun chooseSheetFile(id: String, name: String, data: ByteArray) = actOn(id) { store ->
        if (CharacterSheetFile.Kind.of(name) == null) {
            store.reportFailure(PageFailure.NotASheet.error(name))
        } else {
            propose(store, id, SheetChange.Attach(name, data))
        }
    }

    /** The user asked to remove the sheet file: asks first. */
    fun proposeSheetRemoval(id: String) = actOn(id) { store -> propose(store, id, SheetChange.Remove) }

    /** The user said yes to the change that waits. */
    fun confirm() {
        val waiting = mutablePending.value ?: return
        mutablePending.value = null
        actOn(waiting.characterId) { store -> apply(store, waiting.characterId, waiting.change) }
    }

    /** The user said no. */
    fun cancel() {
        mutablePending.value = null
    }

    // The portrait

    /** Keeps the PNG the app module scaled as the character's portrait, in place of the one it has. */
    fun savePortrait(id: String, png: ByteArray) = editPortrait(id) { it.save(png) }

    fun removePortrait(id: String) = editPortrait(id, PortraitEditor::remove)

    /** Shows what went wrong with a picture or a file the user picked, as a failed change shows. */
    fun reportFailure(failure: PageFailure, name: String = "") = session.act { made ->
        made.store.value.reportFailure(failure.error(name))
    }

    private fun pageOf(store: CharacterStore, selection: Flow<String?>): Flow<CharacterPageState?> =
        combine(
            store.roster, store.characterSheetFiles, selection, boonInputs(store), store.claimableRewards
        ) { roster, files, id, boons, rewards ->
            roster.characters.firstOrNull { it.id == id }?.let { record ->
                val claimable = rewards[record.id].orEmpty()
                val links = AccessLinkIndex(roster.characters)
                val state = BoonsState.of(roster.boons(record.id), boons, links, claimable)
                val ledger = LedgerState.ofCampaign(record, roster, links)
                CharacterPageState.of(record, PageParts(files[record.id], state, claimable, ledger))
            }
        }

    /** What the store knows of the boons' PDFs, again whenever one of its flows changes. */
    private fun boonInputs(store: CharacterStore): Flow<BoonInputs> =
        combine(store.boonFiles, store.unavailableBoons, store.isDownloadingBoons, store.boonDownloads) {
                files, unavailable, isDownloading, downloads ->
            BoonInputs(files, unavailable, isDownloading, hasLibrary = downloads != null)
        }

    /**
     * The open session's page, again whenever the roster, the selection or the open session changes. A session of
     * another character than the selected one is closed, and so is one whose page closes itself.
     */
    private fun sessionPageOf(store: CharacterStore, selection: Flow<String?>): Flow<SessionPageState?> =
        combine(store.roster, selection, openSession, store.claimableRewards, store.chronicleFiles) {
                roster, selected, open, rewards, _ ->
            when {
                open == null -> null
                open.characterId != selected -> SessionPageState.Closed
                else -> {
                    val claimable = rewards[open.characterId].orEmpty()
                    SessionPageState.of(roster, open.characterId, open.sessionId, claimable)
                        .withSheet(store, roster)
                }
            }
        }
            .onEach { if (it == SessionPageState.Closed) openSession.value = null }
            .map { it.takeIf { page -> page != SessionPageState.Closed } }

    /** The page with its chronicle sheet, which only the store knows (the files). */
    private fun SessionPageState.withSheet(store: CharacterStore, roster: CharacterRoster): SessionPageState {
        if (this !is SessionPageState.Details) return this
        // `of` made the details from this record and session, so both are there.
        val record = roster.characters.first { it.id == session.characterId }
        val played = record.sessions.first { it.id == session.sessionId }.session
        return SessionPageState.Details(session.copy(chronicle = store.sheetOf(record, played)))
    }

    private fun playedSession(store: CharacterStore, characterId: String, sessionId: String): PlayedSession? =
        store.roster.value.characters.firstOrNull { it.id == characterId }
            ?.sessions?.firstOrNull { it.id == sessionId }?.session

    private fun changeSettings(id: String, change: (CharacterSettings) -> CharacterSettings) =
        actOn(id) { store -> store.update(id, change) }

    /**
     * Runs `work` in the lane on the store shown now, only when it has the character `id`. A change that arrives late
     * (a field saving as the page goes, the notes' last pause) may find another store shown: leaving the demo shows
     * the user's own, and `update` would add the demo character's settings to it, kept and never shown.
     */
    /** As `actOn`, with the pictures of the account shown: the demo's pictures stay apart from the user's. */
    private fun editPortrait(id: String, edit: (PortraitEditor) -> Unit) = session.act { made ->
        val store = made.store.value
        if (store.hasCharacter(id)) edit(PortraitEditor(id, store, portraits.of(made.mode.value)))
    }

    private fun actOn(id: String, work: (CharacterStore) -> Unit) = session.act { made ->
        val store = made.store.value
        if (store.hasCharacter(id)) work(store)
    }

    private fun CharacterStore.hasCharacter(id: String): Boolean = roster.value.characters.any { it.id == id }

    private fun saveNotes(store: CharacterStore, edit: NotesEdit) {
        // See `actOn`: notes typed just before leaving the demo stay out of the user's own store.
        if (!store.hasCharacter(edit.characterId) || store.settings(edit.characterId).notes == edit.text) return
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

    /** The session `sessionId` of the character `characterId`, whose page is open. */
    private data class OpenSession(val characterId: String, val sessionId: String)

    private companion object {
        const val NOTES_BUFFER = 64
    }
}
