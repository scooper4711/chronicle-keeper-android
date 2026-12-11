package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.attach
import io.github.scooper4711.chroniclekeeper.record.store.attachChronicle
import io.github.scooper4711.chroniclekeeper.record.store.clearWarning
import io.github.scooper4711.chroniclekeeper.record.store.deleteUnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.store.keep
import io.github.scooper4711.chroniclekeeper.record.store.removeChronicle
import io.github.scooper4711.chroniclekeeper.record.store.sessionElsewhere
import io.github.scooper4711.chroniclekeeper.record.store.useSheetAmount
import io.github.scooper4711.chroniclekeeper.record.wealth.currency
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/**
 * What the user does with a session's chronicle sheet (`ChronicleSheetSection`, `ChronicleMenu`, `SheetConfirmation`):
 * a PDF the user chose goes to the confirmation, whose fields the user types, and only Keep gives it to the store
 * (cancel leaves the store as it was, as in the Swift); a sheet is removed, and an unreported one deleted, attached
 * to a listed adventure or moved to the character it seems to be for. Every change goes through the store's lane and
 * runs only when the store shown has the character: a change that arrives after the demo ended must not reach the
 * user's own store (see `CharacterPageScreen.actOn`). `now` is the day a new sheet starts on.
 */
class ChronicleScreen internal constructor(
    private val session: SessionLane,
    private val now: () -> Instant = Instant::now
) {
    private val candidate = MutableStateFlow<SheetCandidate?>(null)
    private val mutableConfirmation = MutableStateFlow<SheetConfirmationState?>(null)

    /**
     * The confirmation that waits for the user's Keep or Cancel; null for none. It is the screen's, so it outlives a
     * rotation. It follows the store: a character that is gone closes it for good.
     */
    val confirmation: StateFlow<SheetConfirmationState?> = mutableConfirmation.asStateFlow()

    private val mutableButtons = MutableStateFlow<Map<String, ChronicleButtonState>>(emptyMap())

    /**
     * The button beside each adventure's title (`ChronicleButton`), by the adventure's session ID: the sessions' IDs
     * are the account's own, so no two characters share one.
     */
    val buttons: StateFlow<Map<String, ChronicleButtonState>> = mutableButtons.asStateFlow()

    init {
        session.show(mutableButtons) { made ->
            made.store.followLatest { store ->
                combine(store.roster, store.chronicleFiles) { roster, files ->
                    roster.characters.flatMap { record ->
                        record.sessions.map { it.id to store.buttonOf(record, it.session, files.containsKey(it.id)) }
                    }.toMap()
                }
            }
        }
        session.show(mutableConfirmation) { made ->
            made.store.followLatest { store ->
                combine(store.roster, candidate) { roster, waiting ->
                    waiting?.let { open ->
                        val record = roster.characters.firstOrNull { it.id == open.characterId }
                        // A character gone in a refresh closes the confirmation for good, and drops the PDF's bytes.
                        if (record == null) candidate.compareAndSet(open, null)
                        record?.let { SheetConfirmations.of(open, it, roster) }
                    }
                }
            }
        }
    }

    // The confirmation

    /** A PDF the user chose as the sheet of a session; anything else shows as a failed change. From any thread. */
    fun attach(characterId: String, sessionId: String, pdf: ByteArray) = withSession(characterId, sessionId) { s ->
        if (isPdf(pdf)) open(s, pdf, isAttached = false) else s.store.reportFailure(PageFailure.NotAPdf.error())
    }

    /** A PDF the user chose as the sheet of a session paizo.com doesn't list yet (`AddChronicleMenu`). */
    fun addChronicle(characterId: String, pdf: ByteArray) = session.act { made ->
        val store = made.store.value
        val record = store.roster.value.characters.firstOrNull { it.id == characterId } ?: return@act
        if (!isPdf(pdf)) return@act store.reportFailure(PageFailure.NotAPdf.error())
        val sheet = UnreportedSheet.session(UUID.randomUUID().toString(), SheetReading(), record.summary)
        candidate.value = candidateOf(record, sheet, pdf, isAttached = false)
    }

    /** "Enter Sheet Values..." and "Check Sheet Values...": the attached sheet, with what was kept for it. */
    fun check(characterId: String, sessionId: String) = withSession(characterId, sessionId) { s ->
        val file = s.store.chronicleFiles.value[s.session.id] ?: return@withSession
        val pdf = try {
            file.readBytes()
        } catch (_: IOException) {
            return@withSession s.store.reportFailure(PageFailure.SheetUnreadable.error(file.name))
        }
        open(s, pdf, isAttached = true)
    }

    /** The user typed in a field. */
    fun type(field: SheetField, text: String) {
        // One atomic change: a keystroke racing Keep's clearing on the lane must not bring the kept candidate back.
        candidate.update { it?.withDraft(it.draft.with(field, text)) }
    }

    /** The user chose the day played, for a sheet added ahead of its report. */
    fun setDay(day: Instant) {
        candidate.update { it?.withDraft(it.draft.copy(day = day)) }
    }

    /**
     * Keep: the PDF is saved as shown (an attached sheet read again is already saved) and the values as they stand
     * are kept, as the sheet's reading. A sheet that couldn't be saved keeps no reading. Nothing happens while a field
     * holds text that isn't a value.
     */
    fun keep() = session.act { made ->
        val store = made.store.value
        val waiting = candidate.value ?: return@act
        val record = store.recordOf(waiting.characterId) ?: return@act
        val state = SheetConfirmations.of(waiting, record, store.roster.value)
        if (!state.canKeep) return@act
        val isSaved = waiting.isAttached || store.attachChronicle(waiting.pdf, waiting.session, record.id)
        if (isSaved) store.keep(SheetConfirmations.corrected(waiting, record), waiting.session, record.id)
        candidate.value = null
    }

    /** Cancel: the store is left as it was. */
    fun cancel() {
        candidate.value = null
    }

    // The sheet and its warnings

    /** "Remove": takes a reported session's sheet away, and what was read from it. */
    fun remove(characterId: String, sessionId: String) =
        withSession(characterId, sessionId) { it.store.removeChronicle(it.session, characterId) }

    /** "Delete the Chronicle": an unreported sheet and everything it gave. */
    fun delete(characterId: String, sessionId: String) =
        withSession(characterId, sessionId) { it.store.deleteUnreportedSheet(it.session, characterId) }

    /** "Attach to Another Adventure...": files an unreported sheet under one of the character's reported sessions. */
    fun attachTo(characterId: String, sessionId: String, adventureId: String) =
        withSession(characterId, sessionId) { s ->
            val target = s.record.sessions.firstOrNull { it.id == adventureId }?.session ?: return@withSession
            s.store.attach(PendingSheetMatcher.Match(s.session, characterId, target, characterId))
        }

    /** "Move to ...": files an unreported sheet under the session of the character it seems to be for. */
    fun move(characterId: String, sessionId: String) = withSession(characterId, sessionId) { s ->
        s.store.sessionElsewhere(s.session, s.record)?.let { s.store.attach(it) }
    }

    /** "Keep Waiting": leaves an unreported sheet where it is, though another character has a session like it. */
    fun keepWaiting(characterId: String, sessionId: String) = withSession(characterId, sessionId) { s ->
        s.store.sessionElsewhere(s.session, s.record)?.let { s.store.clearWarning(it.id, s.session, characterId) }
    }

    /** "Clear Warning": the user is satisfied with the sheet's warning, which has this ID. */
    fun clearWarning(characterId: String, sessionId: String, warningId: String) =
        withSession(characterId, sessionId) { it.store.clearWarning(warningId, it.session, characterId) }

    /** "Use the Sheet's Amount": the gold or credits the sheet gave replace what the ledger has for the adventure. */
    fun useSheetAmount(characterId: String, sessionId: String) =
        withSession(characterId, sessionId) { it.store.useSheetAmount(it.session, characterId) }

    private fun open(sheet: SessionOfCharacter, pdf: ByteArray, isAttached: Boolean) {
        val key = sheet.session.keyWithinCharacter
        val kept = if (isAttached) sheet.record.settings.wealth.sheetReadings[key] else null
        candidate.value = candidateOf(sheet.record, sheet.session, pdf, isAttached, kept)
    }

    private fun candidateOf(
        record: CharacterRecord,
        played: PlayedSession,
        pdf: ByteArray,
        isAttached: Boolean,
        kept: SheetReading? = null
    ): SheetCandidate {
        val currency = CampaignRules(record.campaign).currency
        val draft = SheetConfirmations.startingDraft(kept, played, currency, now())
        return SheetCandidate(record.id, played, pdf, isAttached, kept, draft)
    }

    /** Runs `work` in the lane, only when the store shown has the character and the session. */
    private fun withSession(characterId: String, sessionId: String, work: (SessionOfCharacter) -> Unit) =
        session.act { made ->
            val store = made.store.value
            val record = store.recordOf(characterId) ?: return@act
            val played = record.sessions.firstOrNull { it.id == sessionId }?.session ?: return@act
            work(SessionOfCharacter(store, record, played))
        }

    private fun CharacterStore.recordOf(id: String): CharacterRecord? =
        roster.value.characters.firstOrNull { it.id == id }

    /** A session of a character the store has, with the store. */
    private class SessionOfCharacter(val store: CharacterStore, val record: CharacterRecord, val session: PlayedSession)

    private companion object {
        /** A PDF starts with its header, though some files have a few bytes before it (the specification's 1024). */
        const val HEADER = "%PDF-"
        const val HEADER_WINDOW = 1024

        fun isPdf(data: ByteArray): Boolean {
            val start = String(data, 0, minOf(data.size, HEADER_WINDOW), Charsets.ISO_8859_1)
            return HEADER in start
        }
    }
}
