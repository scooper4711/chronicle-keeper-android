package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.recordfiles.CSVTable
import io.github.scooper4711.chroniclekeeper.recordfiles.Column
import io.github.scooper4711.chroniclekeeper.recordfiles.PurchasesFile
import io.github.scooper4711.chroniclekeeper.recordfiles.SessionsFile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a file is, by its headings alone: people rename files. */
@Serializable
enum class FileKind(
    /** The headings that only this kind has, one of which is enough. */
    private val marks: List<String> = emptyList(),
    /** The columns without which no line can be read. */
    private val needed: List<Column> = emptyList(),
    private val headings: List<String> = emptyList()
) {
    @SerialName("purchases")
    Purchases(
        marks = listOf(PurchasesFile.Heading.Item.heading),
        needed = listOf(PurchasesFile.Heading.Character, PurchasesFile.Heading.Item),
        headings = PurchasesFile.headings
    ),

    @SerialName("sessions")
    Sessions(
        marks = listOf(SessionsFile.Heading.Date.heading, SessionsFile.Heading.Scenario.heading),
        needed = listOf(SessionsFile.Heading.Character),
        headings = SessionsFile.headings
    ),

    @SerialName("characters")
    Characters(marks = listOf("Starting Level", "Starting Gold", "Sheet Link", "Portrait")),

    @SerialName("sheets")
    Sheets,

    @SerialName("backup")
    Backup;

    internal fun state(table: CSVTable): FileReport.State {
        if (this != Purchases && this != Sessions) return FileReport.State.NotImported(this)
        val lacking = needed.firstOrNull { !table.has(it.heading) } ?: return FileReport.State.Read(this)
        return FileReport.State.LacksColumn(lacking.heading)
    }

    internal fun unknownHeadings(table: CSVTable): List<String> =
        if (headings.isEmpty()) emptyList() else table.headingsBesides(headings)

    internal companion object {
        /** The kinds the headings fit. The two that only the app writes have columns no other has. */
        fun fitting(table: CSVTable): List<FileKind> = when {
            table.has("Cleared Warnings") || table.has("Character Part") -> listOf(Sheets)
            table.has("Format") && table.has("App") -> listOf(Backup)
            else -> entries.filter { kind -> kind.marks.any(table::has) }
        }
    }
}
