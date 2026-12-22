package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetChecker
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetDraft
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.currency
import java.time.Instant

/**
 * A PDF that waits for the user's confirmation as a session's chronicle sheet (`SheetCandidate`), with the values the
 * user has typed so far. `kept` is what the store holds of the sheet when it is the attached one, read again. Not a
 * data class: the PDF's bytes are compared by identity.
 */
class SheetCandidate(
    val characterId: String,
    val session: PlayedSession,
    val pdf: ByteArray,
    val isAttached: Boolean,
    val kept: SheetReading?,
    val draft: SheetDraft
) {
    /** This candidate with the fields as they are now. */
    fun withDraft(changed: SheetDraft) = SheetCandidate(characterId, session, pdf, isAttached, kept, changed)
}

/** One field of the confirmation (`SheetFields.field`): its title, what could be typed, and what is wrong with it. */
data class SheetFieldState(
    val field: SheetField,
    val title: String,
    val prompt: String,
    val text: String,
    /** The text isn't a value: Keep waits until it is corrected or emptied. Null when it is. */
    val error: String?,
    /** How the value disagrees with the session or the ledger (`SheetWarningText`); null when it doesn't. */
    val warning: String?
)

/**
 * The confirmation (`SheetConfirmation`, `SheetFields`): a session's sheet beside the fields the user types its values
 * into, each with what is wrong with it underneath. Android reads nothing from a sheet, so the fields begin empty (or
 * with what was kept for the sheet earlier). A sheet added ahead of its report (R1.14) also asks for its scenario
 * number and the day it was played. The page itself and the screen are drawn by package E5b.
 */
class SheetConfirmationState(
    val characterId: String,
    /** The session's ID, or the new sheet's own. */
    val sessionId: String,
    val pdf: ByteArray,
    val isAttached: Boolean,
    /** "New Chronicle Sheet" for a sheet not yet kept, else the adventure's title. */
    val adventure: String,
    val isReported: Boolean,
    /** The adventure's warning, shown under its title for a reported session. */
    val adventureWarning: String?,
    /** Where the values come from, above the fields. */
    val note: String,
    /** "paizo.com doesn't list this session yet..."; null for a reported session. */
    val unreportedNote: String?,
    val fields: List<SheetFieldState>,
    /** The day played, for a sheet added ahead of its report; null otherwise. */
    val day: Instant?,
    /** "Gold includes Earn Income only where ...". */
    val fundsNote: String,
    val canKeep: Boolean
) {
    val title: String
        get() = SheetConfirmationText.TITLE

    val keepText: String
        get() = SheetConfirmationText.KEEP

    val cancelText: String
        get() = SheetConfirmationText.CANCEL

    val dayTitle: String
        get() = SheetConfirmationText.DAY_PLAYED
}

/** The confirmation's words, as the Swift has them. */
object SheetConfirmationText {
    const val TITLE = "Chronicle Sheet"
    const val KEEP = "Keep"
    const val CANCEL = "Cancel"
    const val NEW_SHEET = "New Chronicle Sheet"
    const val DAY_PLAYED = "Day Played"
    const val UNREPORTED_NOTE = "paizo.com doesn't list this session yet. The sheet counts right away, and goes to " +
        "its session when the GM reports it."
    const val KEPT_NOTE = "These are the values you kept for this sheet. Correct them here, or empty one " +
        "to have the app work it out as it does without a sheet."

    /** The Swift's note for a sheet nothing could be read from, which is every sheet here. */
    // The app reads nothing from a sheet (requirement A2.2), so it doesn't say it tried.
    const val TYPED_NOTE = "Type the values from this sheet, or leave them empty."
    const val NUMBER_ERROR = "This isn't a number the app can read. Correct it, or empty the field."
    const val CODE_ERROR = "This isn't a scenario number: write it as 6-04, Quest 14 or Bounty 19."

    fun fundsNote(money: String): String = "$money includes Earn Income only where the GM wrote it in. Empty a " +
        "value you'd rather the app worked out as it does without a sheet."

    fun money(currency: Currency): String = if (currency == Currency.Credits) "Credits" else "Gold"
}

/** Makes the confirmation of a candidate, and the reading it would keep. */
object SheetConfirmations {
    /** The confirmation of `candidate` as the roster has the character now. */
    fun of(candidate: SheetCandidate, record: CharacterRecord, roster: CharacterRoster): SheetConfirmationState {
        val session = candidate.session
        val currency = CampaignRules(record.campaign).currency
        val unreadable = candidate.draft.unreadableFields(currency)
        val mismatches = mismatches(candidate, record, roster, currency)
        val isNew = !session.isReported && record.settings.wealth.sheetReadings[session.keyWithinCharacter] == null
        return SheetConfirmationState(
            characterId = candidate.characterId,
            sessionId = session.id,
            pdf = candidate.pdf,
            isAttached = candidate.isAttached,
            adventure = if (isNew) SheetConfirmationText.NEW_SHEET else session.adventure.shownTitle,
            isReported = session.isReported,
            adventureWarning = if (session.isReported) message(mismatches, SheetMismatch.Kind.Adventure) else null,
            note = if (candidate.kept != null) SheetConfirmationText.KEPT_NOTE else SheetConfirmationText.TYPED_NOTE,
            unreportedNote = if (session.isReported) null else SheetConfirmationText.UNREPORTED_NOTE,
            fields = fields(candidate, currency, unreadable, mismatches),
            day = if (session.isReported) null else candidate.draft.day,
            fundsNote = SheetConfirmationText.fundsNote(SheetConfirmationText.money(currency)),
            canKeep = unreadable.isEmpty() && (session.isReported || candidate.draft.hasCode)
        )
    }

    /** The values as they stand in the fields, over what was kept for the sheet: what Keep gives the store. */
    fun corrected(candidate: SheetCandidate, record: CharacterRecord): SheetReading =
        candidate.draft.reading(candidate.kept ?: SheetReading(), CampaignRules(record.campaign).currency)

    /**
     * How the values as they stand disagree with the session and the ledger. Gold that an earlier reading of this
     * sheet put in the ledger doesn't count: keeping replaces it (R5.11).
     */
    private fun mismatches(
        candidate: SheetCandidate,
        record: CharacterRecord,
        roster: CharacterRoster,
        currency: Currency
    ): List<SheetMismatch> {
        val session = candidate.session
        val entered = record.settings.wealth.earned[session.keyWithinCharacter]
        val isSheetsOwn = candidate.isAttached && entered != null && entered == candidate.kept?.funds
        val reading = candidate.draft.reading(candidate.kept ?: SheetReading(), currency)
        return SheetChecker(record, roster).mismatches(reading, session)
            .filter { it.kind != SheetMismatch.Kind.Funds || !isSheetsOwn }
    }

    private fun fields(
        candidate: SheetCandidate,
        currency: Currency,
        unreadable: Set<SheetField>,
        mismatches: List<SheetMismatch>
    ): List<SheetFieldState> {
        val money = SheetConfirmationText.money(currency)
        val prompts = listOf(
            Triple(SheetField.Code, "Scenario Number", "6-04"),
            Triple(SheetField.CharacterNumber, "Character Number", "123456-2001"),
            Triple(SheetField.Xp, "XP", "4"),
            Triple(SheetField.Funds, money, if (currency == Currency.Credits) "220" else "11.2")
        )
        return prompts.filter { (field, _, _) -> field != SheetField.Code || !candidate.session.isReported }
            .map { (field, title, prompt) ->
                val error = if (field in unreadable) errorOf(field) else null
                val warning = if (error == null) message(mismatches, kindOf(field)) else null
                SheetFieldState(field, title, prompt, candidate.draft[field], error, warning)
            }
    }

    private fun errorOf(field: SheetField) =
        if (field == SheetField.Code) SheetConfirmationText.CODE_ERROR else SheetConfirmationText.NUMBER_ERROR

    private fun message(mismatches: List<SheetMismatch>, kind: SheetMismatch.Kind): String? =
        mismatches.firstOrNull { it.kind == kind }?.message

    private fun kindOf(field: SheetField): SheetMismatch.Kind = when (field) {
        SheetField.CharacterNumber -> SheetMismatch.Kind.Character
        SheetField.Xp -> SheetMismatch.Kind.Xp
        SheetField.Funds -> SheetMismatch.Kind.Funds
        SheetField.Code -> SheetMismatch.Kind.Adventure
    }

    /** The first draft of a candidate: what was kept for an attached sheet read again, and today for a new day. */
    fun startingDraft(kept: SheetReading?, session: PlayedSession, currency: Currency, now: Instant): SheetDraft {
        val draft = SheetDraft.of(kept ?: SheetReading(), currency)
        if (session.isReported) return draft
        // The day the user chose earlier; a new sheet starts on today, as few are added later than that.
        return draft.copy(day = kept?.playedOn?.let { SheetDay.localDate(it) } ?: now)
    }
}
