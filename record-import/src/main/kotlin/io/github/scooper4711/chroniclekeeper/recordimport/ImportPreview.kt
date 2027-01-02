package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.recordfiles.FileAnswers

/** What an import would do, before anything is written. */
data class ImportPreview(
    /** Set when there is too much to read; everything else is empty then. */
    val refusal: ImportLimits.Refusal? = null,
    /** In the order the player chose them. */
    val files: List<FileReport> = emptyList(),
    /** Every line with something in it, file by file. */
    val lines: List<LineReport> = emptyList(),
    /** The counted Chronicle numbers to confirm, one entry for each character. */
    val numbers: List<CountedNumbers> = emptyList(),
    /** The exact values to write, by character. Characters nothing changes for aren't in it. */
    val changes: List<CharacterChange> = emptyList()
) {
    /** The lines that wait for an answer or a change in the file. */
    val waiting: List<LineReport>
        get() = lines.filter { it.outcome is LineOutcome.Waits }

    fun count(outcome: LineOutcome): Int = lines.count { it.outcome == outcome }

    fun count(note: LineNote): Int = lines.count { note in it.notes }
}

data class FileReport(
    val id: String,
    val name: String,
    val state: State,
    /** Headings the app doesn't know, whose columns are left out. */
    val unknownHeadings: List<String> = emptyList(),
    /** What only the player can settle, once for the whole file. */
    val questions: List<FileAnswers.Question> = emptyList()
) {
    sealed interface State {
        data class Read(val kind: FileKind) : State

        /** The same bytes as an earlier file, so it is read once. */
        data class SameAs(val name: String) : State

        /** The headings fit none of the kinds, or these. */
        data class Unclear(val fits: List<FileKind>) : State

        /** Only a restore takes it in. */
        data class NotImported(val kind: FileKind) : State
        data class LacksColumn(val heading: String) : State
        data class HeadingTwice(val heading: String) : State

        /** The player saves it again as "CSV UTF-8". */
        data object NotUnicode : State
        data class OpenQuote(val line: Int) : State
        data object Empty : State
    }
}

data class LineReport(
    val file: String,
    val line: Int,
    /** The item or the adventure, as the file has it. */
    val text: String,
    val outcome: LineOutcome,
    /** The character's number, once it is known. */
    val character: String? = null,
    val notes: List<LineNote> = emptyList(),
    val boughtAfter: Landing? = null,
    val soldAfter: Landing? = null
)

/**
 * Where a purchase or a sale lands, for the preview to say it in words: "after #2-13", or "after the last
 * adventure up to February 13" where a spreadsheet made a date of 2-13.
 */
data class Landing(
    /** The session's key; empty for the starting gold. */
    val key: String,
    /** The adventure's title; empty for the starting gold. */
    val title: String,
    /** The day it was played, "2026-12-31". */
    val day: String? = null,
    /** The day in the file, when it gave one and no adventure. */
    val upTo: String? = null
)

/** The Chronicle numbers in the files that the app only counted, for the player to compare with their papers. */
data class CountedNumbers(
    val character: String,
    val numbers: List<Number>,
    /** How many lines wait for it. */
    val lines: Int
) {
    data class Number(val number: Int, val session: Landing)

    /** With the ones of a later file for the same character. */
    internal fun followedBy(later: CountedNumbers): CountedNumbers = copy(
        numbers = (numbers + later.numbers).distinct().sortedBy { it.number },
        lines = lines + later.lines
    )
}
