package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.adventures.PageText.SPACE
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/** sheets.csv: what each chronicle sheet says, and the warnings the player cleared. Only the app writes it. */
object SheetsFile {
    const val NAME = "sheets.csv"

    /** Between the cleared warnings of one sheet. Their own text has colons and dashes, never this. */
    private const val LIST_SEPARATOR = " | "
    private val levelsPattern = Regex("([0-9]+)$SPACE*(?:to|-|\u2013)$SPACE*([0-9]+)")

    internal enum class Heading(override val heading: String) : Column {
        Character("Character"), SessionID("Session ID"), Scenario("Scenario"), PlayerNumber("Player Number"),
        CharacterPart("Character Part"), XP("XP"), Gold("Gold"), EventCode("Event Code"), Source("Source"),
        ClearedWarnings("Cleared Warnings"), Title("Title"), Levels("Levels"), PlayedOn("Played On"), Added("Added"),
        File("File"), Origin("Origin")
    }

    val headings: List<String> = Heading.entries.map { it.heading }

    fun data(characters: List<CharacterRecord>): ByteArray = csvData(
        Heading.entries,
        characters.flatMap { character ->
            character.settings.wealth.sheetReadings.toSortedMap().map { (key, reading) ->
                read(reading, character) + filed(reading) + (Heading.SessionID to key)
            }
        }
    )

    fun rows(table: CSVTable, answers: FileAnswers = FileAnswers()): List<Row> {
        val parser = CellParser(table, listOf(Heading.XP, Heading.Gold), listOf(Heading.PlayedOn), answers)
        return table.lines.map { Row(it.number, LineReader(it, parser)) }
    }

    /** What the sheet says. */
    private fun read(reading: SheetReading, character: CharacterRecord): Map<Heading, String> = mapOf(
        Heading.Character to character.id,
        Heading.Scenario to reading.code?.let(ScenarioText::text).orEmpty(),
        Heading.PlayerNumber to reading.playerNumber.orEmpty(),
        Heading.CharacterPart to reading.characterPart.orEmpty(),
        Heading.XP to reading.xp?.let(DecimalText::text).orEmpty(),
        Heading.Gold to character.amountText(reading.funds),
        Heading.EventCode to reading.eventCode.orEmpty(),
        Heading.Source to reading.source.word
    )

    /** What the app knows of the sheet besides. */
    private fun filed(reading: SheetReading): Map<Heading, String> = mapOf(
        Heading.ClearedWarnings to reading.clearedWarnings.sorted().joinToString(LIST_SEPARATOR),
        Heading.Title to reading.title.orEmpty(),
        // "1-4" would be a day in January to a spreadsheet.
        Heading.Levels to reading.levels?.let { "${it.lowest} to ${it.highest}" }.orEmpty(),
        Heading.PlayedOn to reading.playedOn.orEmpty(),
        Heading.Added to reading.addedAt?.let(MomentText::text).orEmpty(),
        Heading.File to reading.pendingFile.orEmpty(),
        Heading.Origin to reading.origin.orEmpty()
    )

    /** "1 to 4", or "1-4" as people write it. */
    private fun levels(text: String): LevelRange? {
        val (first, second) = levelsPattern.matchEntire(text)?.destructured ?: return null
        val lowest = PageText.integer(first)?.takeIf { it in Limits.characterLevel } ?: return null
        val highest = PageText.integer(second)?.takeIf { it in Limits.characterLevel } ?: return null
        return if (lowest > highest) null else LevelRange(lowest, highest)
    }

    private fun warnings(text: String): Set<String> =
        text.split(LIST_SEPARATOR).filter { it.isNotEmpty() }.toSet()

    /** The word the saved file has for it too: "pdfText". */
    private val SheetReading.Source.word: String
        get() = name.replaceFirstChar { it.lowercaseChar() }

    class Row internal constructor(val number: Int, reader: LineReader) {
        val character: Cell<String> = reader.text(Heading.Character)
        val sessionID: Cell<String> = reader.text(Heading.SessionID)
        val scenario: Cell<String> = reader.text(Heading.Scenario).map(ScenarioText::code)
        val playerNumber: Cell<String> = reader.text(Heading.PlayerNumber)
        val characterPart: Cell<String> = reader.text(Heading.CharacterPart)
        val xp: Cell<BigDecimal> = reader.number(Heading.XP, Limits.xp)
        val gold: Cell<Amount> = reader.amount(Heading.Gold)
        val eventCode: Cell<String> = reader.text(Heading.EventCode)

        /** The word of a `SheetReading.Source`, or one this version doesn't know. */
        val source: Cell<String> = reader.text(Heading.Source)
        val clearedWarnings: Cell<Set<String>> = reader.text(Heading.ClearedWarnings).map(::warnings)
        val title: Cell<String> = reader.text(Heading.Title)
        val levels: Cell<LevelRange> = reader.text(Heading.Levels).map(::levels)
        val playedOn: Cell<LocalDate> = reader.day(Heading.PlayedOn)
        val added: Cell<Instant> = reader.moment(Heading.Added)

        /** "123456-2001/<id>", and nothing that leads anywhere else. */
        val file: Cell<String> = reader.fileName(Heading.File, parts = 2)

        /** "spreadsheet" for a session from an import, empty for a chronicle sheet; another word is kept as it is. */
        val origin: Cell<String> = reader.text(Heading.Origin)

        /**
         * The reading as the backup has it. `existing` is the app's reading of the same session, whose values stay
         * where the file has no column for them. Null when something in the line can't be read, so that it has to
         * wait: an unreported sheet without its scenario would never find its session.
         */
        fun restored(existing: SheetReading?, currency: Currency): SheetReading? {
            val funds = gold.map { it.copper(currency) }
            if (!isReadable(funds)) return null
            val reading = existing ?: SheetReading(source = SheetReading.Source.Recognized)
            return filed(reading).copy(
                code = scenario.over(reading.code),
                playerNumber = playerNumber.over(reading.playerNumber),
                characterPart = characterPart.over(reading.characterPart),
                xp = xp.map { it.toDouble() }.over(reading.xp),
                funds = funds.over(reading.funds),
                eventCode = eventCode.over(reading.eventCode),
                source = source.map(::sourceOf).over(reading.source) ?: SheetReading.Source.Recognized
            )
        }

        /** The reading with what the app knows of the sheet besides. */
        private fun filed(reading: SheetReading): SheetReading = reading.copy(
            clearedWarnings = clearedWarnings.over(reading.clearedWarnings).orEmpty(),
            title = title.over(reading.title),
            levels = levels.over(reading.levels),
            playedOn = playedOn.map { it.toString() }.over(reading.playedOn),
            addedAt = added.over(reading.addedAt),
            pendingFile = file.over(reading.pendingFile),
            origin = origin.over(reading.origin)
        )

        /** One this version doesn't know counts as the one that needs checking, as in the app's own files. */
        private fun sourceOf(word: String): SheetReading.Source =
            SheetReading.Source.entries.firstOrNull { it.word == word } ?: SheetReading.Source.Recognized

        private fun isReadable(funds: Cell<Long>): Boolean =
            listOf(scenario, xp, funds, levels, playedOn, added, file).all { it.isReadable }
    }
}
