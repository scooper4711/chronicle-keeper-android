package io.github.scooper4711.chroniclekeeper.recordimport

import java.time.Instant
import java.time.temporal.ChronoUnit

/** The import of a player's own files. */
object RecordImport {
    /**
     * What the files would change. It reads nothing and writes nothing else: the same files, record, answers and time
     * always give the same preview, and with it the same values to write.
     */
    fun preview(
        files: List<ImportFile>,
        record: ImportRecord,
        now: Instant,
        answers: ImportAnswers = ImportAnswers()
    ): ImportPreview {
        val sizes = files.map { ImportLimits.FileSize(it.name, it.data.size.toLong()) }
        ImportLimits.refusal(sizes)?.let { return ImportPreview(refusal = it) }
        // Whole seconds, so that a date reads back equal from every file and record it is saved in.
        val moment = now.truncatedTo(ChronoUnit.SECONDS)
        val read = readFiles(files, answers)
        val reckoning = Reckoning(record)
        for (sessions in read.map { it.sessions }.filter { it.isNotEmpty() }) {
            reckoning.add(SessionImport(reckoning.record, moment).step(sessions))
        }
        for (purchases in read.map { it.purchases }.filter { it.isNotEmpty() }) {
            reckoning.add(PurchaseImport(reckoning.record, answers.numbers, moment).step(purchases))
        }
        return reckoning.preview(read.map { it.report })
    }

    private fun readFiles(files: List<ImportFile>, answers: ImportAnswers): List<ReadFile> {
        val names = mutableMapOf<String, String>()
        return files.map { file ->
            val first = names.putIfAbsent(file.id, file.name)
            if (first == null) ReadFile.of(file, answers.files[file.id] ?: ImportFileAnswers())
            else ReadFile.sameAs(first, file)
        }
    }
}

/**
 * What has come together so far. Each file is taken into the record before the next one is looked at, the sessions
 * before the purchases. So two files chosen together give the same as one after the other, and a newer copy of a file
 * beside the old one doubles nothing.
 */
private class Reckoning(private val before: ImportRecord) {
    var record: ImportRecord = before
        private set
    private val reports = mutableListOf<LineReport>()
    private val changes = mutableMapOf<String, CharacterChange>()
    private val numbers = mutableMapOf<String, CountedNumbers>()

    fun add(step: ImportStep) {
        reports += step.reports
        for (change in step.changes) {
            record = record.with(change)
            changes[change.character] = changes[change.character]?.followedBy(change) ?: change
        }
        for (asked in step.numbers) {
            numbers[asked.character] = numbers[asked.character]?.followedBy(asked) ?: asked
        }
    }

    fun preview(files: List<FileReport>): ImportPreview {
        val places = files.map { it.id }.distinct().withIndex().associate { (place, id) -> id to place }
        val characters = before.summaries.map { it.number }
        return ImportPreview(
            files = files,
            lines = reports.sortedWith(compareBy({ places[it.file] }, { it.line })),
            numbers = characters.mapNotNull(numbers::get),
            changes = characters.mapNotNull(changes::get)
        )
    }
}
