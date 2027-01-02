package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase

/** One import after another, as the app will write them. */
internal class ImportTrip(
    var record: ImportRecord = ImportFixture.record(),
    var answers: ImportAnswers = ImportAnswers()
) {
    val wealth: CharacterWealth
        get() = record.settings[ImportFixture.VALERIA]?.wealth ?: CharacterWealth()

    fun preview(vararg files: ImportFile): ImportPreview =
        RecordImport.preview(files.toList(), record, ImportFixture.now, answers)

    fun write(vararg files: ImportFile): ImportPreview = preview(*files).also { preview ->
        for (change in preview.changes) record = record.with(change)
    }

    fun answer(line: Int, file: ImportFile, change: (LineAnswer) -> LineAnswer) {
        answerFile(file) { it.copy(lines = it.lines + (line to change(it.lines[line] ?: LineAnswer()))) }
    }

    fun answerFile(file: ImportFile, change: (ImportFileAnswers) -> ImportFileAnswers) {
        val existing = answers.files[file.id] ?: ImportFileAnswers()
        answers = answers.copy(files = answers.files + (file.id to change(existing)))
    }

    /** What the player has typed for Valeria before the import. */
    fun have(change: (CharacterWealth) -> CharacterWealth) {
        val settings = record.settings[ImportFixture.VALERIA] ?: CharacterSettings()
        val changed = settings.copy(wealth = change(settings.wealth))
        record = record.copy(settings = record.settings + (ImportFixture.VALERIA to changed))
    }
}

internal fun ImportPreview.line(number: Int): LineReport = lines.first { it.line == number }

internal val ImportPreview.outcomes: List<LineOutcome>
    get() = lines.map { it.outcome }

internal val ImportPreview.added: List<Purchase>
    get() = changes.flatMap { it.added }

internal val ImportPreview.changedSessions: List<String>
    get() = changes.first().sessions.map { it.session.keyWithinCharacter }

internal fun waits(reason: WaitReason) = LineOutcome.Waits(reason)
