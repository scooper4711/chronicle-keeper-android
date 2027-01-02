package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.recordfiles.CSVTable
import io.github.scooper4711.chroniclekeeper.recordfiles.FileAnswers
import io.github.scooper4711.chroniclekeeper.recordfiles.PurchasesFile
import io.github.scooper4711.chroniclekeeper.recordfiles.SessionsFile
import io.github.scooper4711.chroniclekeeper.recordfiles.UnreadableTable

/** A file with its rows, as far as it can be read. */
internal class ReadFile(
    val report: FileReport,
    val purchases: List<PurchaseLine> = emptyList(),
    val sessions: List<SessionLine> = emptyList()
) {
    companion object {
        fun of(file: ImportFile, answers: ImportFileAnswers): ReadFile = try {
            of(file, CSVTable.of(file.data), answers)
        } catch (unreadable: UnreadableTable) {
            ReadFile(FileReport(file.id, file.name, state(unreadable)))
        }

        /** The same bytes as `first`, which is read already. */
        fun sameAs(first: String, file: ImportFile): ReadFile =
            ReadFile(FileReport(file.id, file.name, FileReport.State.SameAs(first)))

        private fun of(file: ImportFile, table: CSVTable, answers: ImportFileAnswers): ReadFile {
            val fits = FileKind.fitting(table)
            val kind = fits.singleOrNull() ?: answers.kind
                ?: return ReadFile(FileReport(file.id, file.name, FileReport.State.Unclear(fits)))
            val report = FileReport(file.id, file.name, kind.state(table), kind.unknownHeadings(table))
            return when {
                report.state !is FileReport.State.Read -> ReadFile(report)
                kind == FileKind.Purchases -> ofPurchases(report, PurchasesFile.rows(table, answers.reading), answers)
                else -> ofSessions(report, SessionsFile.rows(table, answers.reading), answers)
            }
        }

        private fun ofPurchases(report: FileReport, rows: List<PurchasesFile.Row>, answers: ImportFileAnswers) =
            ReadFile(
                report.copy(questions = questions(rows.flatMap { it.troubles }.map { it.question })),
                purchases = rows.map { AskedLine(report.id, it, it.names, answers) }
            )

        private fun ofSessions(report: FileReport, rows: List<SessionsFile.Row>, answers: ImportFileAnswers) =
            ReadFile(
                report.copy(questions = questions(rows.flatMap { it.troubles }.map { it.question })),
                sessions = rows.map { AskedLine(report.id, it, it.names, answers) }
            )

        private fun questions(asked: List<FileAnswers.Question?>): List<FileAnswers.Question> =
            asked.filterNotNull().distinct().sorted()

        private fun state(unreadable: UnreadableTable): FileReport.State = when (unreadable) {
            is UnreadableTable.HeadingTwice -> FileReport.State.HeadingTwice(unreadable.heading)
            is UnreadableTable.NotUnicode -> FileReport.State.NotUnicode
            is UnreadableTable.OpenQuote -> FileReport.State.OpenQuote(unreadable.row)
            is UnreadableTable.Empty -> FileReport.State.Empty
        }
    }
}
