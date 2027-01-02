package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.currency

/** characters.csv: what the player told the app about each character. */
object CharactersFile {
    const val NAME = "characters.csv"

    internal enum class Heading(override val heading: String) : Column {
        Character("Character"), Name("Name"), StartingLevel("Starting Level"), Track("Track"),
        StartingGold("Starting Gold"), SheetLink("Sheet Link"), Notes("Notes"), Portrait("Portrait")
    }

    val headings: List<String> = Heading.entries.map { it.heading }

    fun data(characters: List<CharacterRecord>): ByteArray = csvData(Heading.entries, characters.map(::cells))

    fun rows(table: CSVTable, answers: FileAnswers = FileAnswers()): List<Row> {
        val numbers = listOf(Heading.StartingLevel, Heading.StartingGold)
        val parser = CellParser(table, numbers, emptyList(), answers)
        return table.lines.map { Row(it.number, LineReader(it, parser)) }
    }

    private fun cells(character: CharacterRecord): Map<Heading, String> {
        val settings = character.settings
        return mapOf(
            Heading.Character to character.id,
            Heading.Name to character.name,
            Heading.StartingLevel to "${settings.startingLevel}",
            Heading.Track to settings.defaultTrack.displayName,
            Heading.StartingGold to character.amountText(settings.wealth.startingFunds),
            Heading.SheetLink to settings.characterSheetLink,
            Heading.Notes to settings.notes,
            Heading.Portrait to settings.portraitFileName
        )
    }

    /** One character as the file has it. The row's number is the spreadsheet's. */
    class Row internal constructor(val number: Int, reader: LineReader) {
        val character: Cell<String> = reader.text(Heading.Character)
        val name: Cell<String> = reader.text(Heading.Name)
        val startingLevel: Cell<Int> = reader.whole(Heading.StartingLevel, Limits.characterLevel)
        val track: Cell<Track> = reader.word(Heading.Track, Track.entries)

        /** Empty for the campaign's own amount. */
        val startingGold: Cell<Amount> = reader.amount(Heading.StartingGold)
        val sheetLink: Cell<String> = reader.text(Heading.SheetLink)
        val notes: Cell<String> = reader.exactText(Heading.Notes)
        val portrait: Cell<String> = reader.fileName(Heading.Portrait, parts = 1)

        /**
         * What the player told about a character the app has, as the backup says it: that wins, empty or not. The
         * portrait isn't settled here, as its file has to be there first.
         */
        fun restored(settings: CharacterSettings, currency: Currency): CharacterSettings {
            val funds = startingGold.map { it.copper(currency) }.over(settings.wealth.startingFunds)
            return settings.copy(
                startingLevel = startingLevel.over(settings.startingLevel) ?: 1,
                defaultTrack = track.over(settings.defaultTrack) ?: Track.Normal,
                characterSheetLink = sheetLink.over(settings.characterSheetLink).orEmpty(),
                notes = notes.over(settings.notes).orEmpty(),
                wealth = settings.wealth.copy(startingFunds = funds)
            )
        }
    }
}

/** What the character's purchases are paid in. */
internal val CharacterRecord.currency: Currency
    get() = CampaignRules(campaign).currency

/** An amount of the character's money as the files write it, without its unit; empty for none. */
internal fun CharacterRecord.amountText(copper: Long?): String =
    copper?.let { Amount.of(it, currency).toString() }.orEmpty()
