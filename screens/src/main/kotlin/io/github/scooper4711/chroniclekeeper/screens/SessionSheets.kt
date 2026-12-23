package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.sessionElsewhere
import io.github.scooper4711.chroniclekeeper.record.store.sessionsWithoutSheet
import io.github.scooper4711.chroniclekeeper.record.store.sheetWarnings

/** What the store holds of one session's sheet, as its section draws it (`SessionSheet`). */
internal fun CharacterStore.sheetOf(record: CharacterRecord, session: PlayedSession): ChronicleSheetState {
    val match = sessionElsewhere(session, record)
    val name = match?.let { found ->
        roster.value.characters.firstOrNull { it.id == found.to }?.name ?: found.to
    }.orEmpty()
    val parts = SheetParts(
        file = chronicleFiles.value[session.id],
        warnings = sheetWarnings(session, record),
        elsewhere = match?.let {
            ElsewhereState(UnreportedText.elsewhere(it.session.adventure.shownTitle, name), name)
        },
        // Every row's menu asks in the Swift; only an unreported sheet's removal uses the adventures.
        withoutSheet = if (session.isReported) emptyList() else sessionsWithoutSheet(record)
    )
    return ChronicleSheetState.of(session, record, parts)
}

/** The button beside an adventure's title (`ChronicleButton`): the sheet's sign, or the way to attach one. */
data class ChronicleButtonState(val isAttached: Boolean, val hasWarnings: Boolean) {
    /** Which symbol the button shows. */
    val kind: Kind
        get() = when {
            hasWarnings -> Kind.Warning
            isAttached -> Kind.Attached
            else -> Kind.Add
        }

    /** What TalkBack says. */
    val label: String
        get() = when (kind) {
            Kind.Warning -> "Chronicle sheet, with warnings"
            Kind.Attached -> "Chronicle sheet"
            Kind.Add -> "Attach chronicle sheet"
        }

    /** What a long press says. */
    val help: String
        get() = when (kind) {
            Kind.Warning -> "This adventure's chronicle sheet has a warning: see the adventure's details"
            Kind.Attached -> "This adventure's chronicle sheet"
            Kind.Add -> "Attach this adventure's chronicle sheet"
        }

    enum class Kind { Warning, Attached, Add }
}

/** The button of one adventure: it shows the warning's sign while the sheet has warnings the user hasn't cleared. */
internal fun CharacterStore.buttonOf(record: CharacterRecord, session: PlayedSession, isAttached: Boolean) =
    ChronicleButtonState(
        isAttached,
        hasWarnings = sheetWarnings(session, record).isNotEmpty() || sessionElsewhere(session, record) != null
    )

/** The sheet's pages under its details (`ChroniclePages`): a sheet is one page, a longer PDF shows its start. */
object ChroniclePages {
    const val LIMIT = 3
    const val UNREADABLE = "The sheet can't be shown here."
    const val OPEN_SHEET = "Open the Sheet"
    const val LABEL = "Chronicle sheet"
    const val HINT = "Opens the sheet"

    /** How many of the PDF's pages are drawn. */
    fun shown(pageCount: Int): Int = minOf(pageCount, LIMIT)

    /** "Showing 3 of 5 pages. Open the sheet for the rest."; null when every page is drawn. */
    fun moreNote(pageCount: Int): String? =
        if (pageCount > LIMIT) "Showing $LIMIT of $pageCount pages. Open the sheet for the rest." else null
}
