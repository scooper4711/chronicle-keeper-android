package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.sheets.summary
import io.github.scooper4711.chroniclekeeper.record.wealth.currency
import io.github.scooper4711.chroniclekeeper.record.wealth.purchaseCount
import java.io.File
import java.time.Instant

/** What the sheet's menu offers (`ChronicleMenu`), with the Swift's words. */
enum class ChronicleItem(val title: String) {
    Open("Open"),
    Share("Share"),

    /** A sheet with nothing kept for it: the confirmation opens on it, for the user to type the values. */
    // Not the Swift's "Read Sheet" and "Check What Was Read": nothing is read here, the user types the values.
    Read("Enter Sheet Values\u2026"),
    Check("Check Sheet Values\u2026"),
    Remove("Remove"),
    AttachPdf("Attach PDF\u2026"),

    /** A paper sheet is a photo from the camera app (no scanner on Android), which becomes the sheet's PDF. */
    TakePicture("Take a Picture\u2026"),

    /** An unreported sheet is its session, so removing it asks first. */
    RemoveAsking("Remove\u2026");

    companion object {
        /** The ways to add a sheet; a picture only where the device has a camera, which the app asks the system. */
        fun adding(hasCamera: Boolean): List<ChronicleItem> =
            if (hasCamera) listOf(AttachPdf, TakePicture) else listOf(AttachPdf)
    }
}

/** One warning about a sheet, with its buttons (`SheetWarningRow`): nothing is blocked, the user clears it. */
data class SheetWarningState(val id: String, val message: String, val isFunds: Boolean) {
    /** "Use the Sheet's Amount" shows on the funds warning only. */
    val offersSheetAmount: Boolean
        get() = isFunds

    companion object {
        const val USE_AMOUNT = LedgerText.USE_SHEET_AMOUNT
        const val CLEAR = LedgerText.CLEAR_WARNING

        fun of(mismatch: SheetMismatch) =
            SheetWarningState(mismatch.id, mismatch.message, mismatch.kind == SheetMismatch.Kind.Funds)
    }
}

/** An unreported sheet whose session seems reported for another character (`SheetElsewhereRow`, R1.15). */
data class ElsewhereState(val text: String, val characterName: String) {
    /** "Move to Sample Friend". */
    val moveText: String
        get() = "Move to $characterName"

    companion object {
        const val KEEP_WAITING = "Keep Waiting"
    }
}

/** A reported adventure without a sheet, where an unreported one could go (`AdventureChooser`). */
data class AdventureChoice(val sessionId: String, val title: String, val day: Instant?)

/** What removing an unreported sheet asks (`UnreportedRemoval`): delete it, or attach it to a listed adventure. */
data class RemovalState(val message: String, val choices: List<AdventureChoice>) {
    /** "Attach to Another Adventure..." shows only where there is an adventure to attach to. */
    val offersAttaching: Boolean
        get() = choices.isNotEmpty()

    companion object {
        const val TITLE = "Remove This Chronicle?"
        const val DELETE = "Delete the Chronicle"
        const val ATTACH = "Attach to Another Adventure\u2026"
        const val CHOOSER_TITLE = "Attach the Chronicle To"
    }
}

/** What the store knows of one session's sheet, besides the roster (`SessionSheet`). */
data class SheetParts(
    /** The sheet's PDF in the library; null for none. */
    val file: File?,
    val warnings: List<SheetMismatch> = emptyList(),
    val elsewhere: ElsewhereState? = null,
    /** The character's reported adventures without a sheet; looked up only for an unreported sheet. */
    val withoutSheet: List<SessionProgress> = emptyList()
)

/**
 * A session's chronicle sheet under its details (`ChronicleSheetSection`): what was kept from it, its warnings, and
 * the menu to attach, open, share or remove it. Without a sheet it is an invitation. The Swift's pages are drawn by
 * the app module from the file.
 */
data class ChronicleSheetState(
    val characterId: String,
    val sessionId: String,
    /** The sheet's PDF in the library; null for none. */
    val file: File?,
    /** "From the sheet: 4 XP ..."; null while nothing is kept for the sheet. */
    val summary: String?,
    val warnings: List<SheetWarningState>,
    val elsewhere: ElsewhereState?,
    val items: List<ChronicleItem>,
    /** What removing asks; null for a reported session, whose sheet is removed at once. */
    val removal: RemovalState?,
    /** Whether the sheet's button shows the warning's sign. */
    val needsAttention: Boolean
) {
    val hasFile: Boolean
        get() = file != null

    /** The menu button's label: the sheet's menu, or the way to attach one. */
    val menuLabel: String
        get() = if (hasFile) "Sheet" else "Attach"

    /** Under the title, where there is no sheet. */
    val invitation: String?
        get() = if (hasFile) null else INVITATION

    /** The menu's items for this device: the ways to attach a sheet are `ChronicleItem.adding`'s. */
    fun itemsFor(hasCamera: Boolean): List<ChronicleItem> = items.flatMap { item ->
        if (item == ChronicleItem.AttachPdf) ChronicleItem.adding(hasCamera) else listOf(item)
    }

    /** Whether "Check Sheet Values" opens the kept values rather than empty fields. */
    val hasReading: Boolean
        get() = summary != null

    companion object {
        const val TITLE = "Chronicle Sheet"
        const val EDIT = "Edit"

        /** The Swift's, without the way to scan a paper sheet or drop a PDF: Android takes a picture of it instead. */
        const val INVITATION = "No chronicle sheet is attached. Attach the PDF from your GM, or take a picture of the paper sheet."
        const val NO_SHEET = "Add Chronicle\u2026"

        fun of(session: PlayedSession, record: CharacterRecord, parts: SheetParts): ChronicleSheetState {
            val reading = record.settings.wealth.sheetReadings[session.keyWithinCharacter]
            val isNew = !session.isReported && reading == null
            val currency = CampaignRules(record.campaign).currency
            return ChronicleSheetState(
                characterId = record.id,
                sessionId = session.id,
                file = parts.file,
                summary = reading?.let { "From the sheet: ${it.summary(currency)}" },
                warnings = if (reading == null) emptyList() else parts.warnings.map(SheetWarningState::of),
                elsewhere = parts.elsewhere,
                items = items(session, parts.file != null, reading, isNew),
                removal = if (session.isReported) null else removal(session, record, parts),
                needsAttention = parts.warnings.isNotEmpty() || parts.elsewhere != null
            )
        }

        private fun items(
            session: PlayedSession,
            hasFile: Boolean,
            reading: SheetReading?,
            isNew: Boolean
        ): List<ChronicleItem> = buildList {
            if (hasFile) {
                add(ChronicleItem.Open)
                add(ChronicleItem.Share)
                add(if (reading == null) ChronicleItem.Read else ChronicleItem.Check)
                if (session.isReported) add(ChronicleItem.Remove)
            } else {
                add(ChronicleItem.AttachPdf)
            }
            if (!session.isReported && !isNew) add(ChronicleItem.RemoveAsking)
        }

        private fun removal(session: PlayedSession, record: CharacterRecord, parts: SheetParts): RemovalState {
            val purchases = record.settings.wealth.purchaseCount(session.keyWithinCharacter)
            val choices = parts.withoutSheet.map {
                AdventureChoice(it.id, it.session.adventure.titleWithLevels, it.date.day)
            }
            return RemovalState(UnreportedText.removalMessage(purchases, choices.isNotEmpty()), choices)
        }
    }
}
