package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.recordfiles.Cell
import io.github.scooper4711.chroniclekeeper.recordfiles.CellTrouble

/** What the app has: the account's characters and sessions, what the player told about them, and the item list. */
data class ImportRecord(
    val summaries: List<CharacterSummary>,
    val sessions: List<PlayedSession>,
    val settings: Map<String, CharacterSettings>,
    val items: ItemFinder
) {
    /** The characters as the app shows them, with their sessions in order and numbered. */
    internal val roster: CharacterRoster
        get() = CharacterRoster(summaries, sessions, settings)

    internal fun with(change: CharacterChange): ImportRecord {
        val existing = settings[change.character] ?: CharacterSettings()
        return copy(settings = settings + (change.character to change.appliedTo(existing)))
    }
}

/** A line with what the player answered to it. */
internal class AskedLine<out Row>(val file: String, val row: Row, val names: Names, answers: ImportFileAnswers) {
    /** What every kind of line has. */
    class Names(
        /** The spreadsheet's row number. */
        val number: Int,
        val character: Cell<String>,
        /** The item or the adventure, as the file has it. */
        val text: String
    )

    val answer: LineAnswer = answers.lines[names.number] ?: LineAnswer()

    /** The player's answers for the whole file, by the text in the Character column. */
    val characters: Map<String, String> = answers.characters

    /** The ID of what the line adds. */
    val ownID: String = ImportFile.idOfLine(names.number, file)

    fun report(outcome: LineOutcome): LineReport = LineReport(file, names.number, names.text, outcome)
}

/** Ends the work on a line with what the preview says of it. No stack is kept: a file can have thousands of them. */
internal class LineStop(val outcome: LineOutcome) : Exception("Reading a line: $outcome", null, false, false) {
    constructor(reason: WaitReason) : this(LineOutcome.Waits(reason))
    constructor(reason: LineRefusal) : this(LineOutcome.Refused(reason))
    constructor(trouble: CellTrouble) : this(
        if (trouble.question == null) WaitReason.Unreadable(trouble.heading, trouble.text)
        else WaitReason.SettledByFile(trouble.heading, trouble.text)
    )
}
