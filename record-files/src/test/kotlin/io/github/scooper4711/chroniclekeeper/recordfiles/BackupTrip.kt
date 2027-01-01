package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency

internal fun table(text: String): CSVTable = CSVTable.of(text.toByteArray())

/** Writes a backup's files, sends them through a spreadsheet, and reads them back. */
internal object BackupTrip {
    val names = listOf(CharactersFile.NAME, SessionsFile.NAME, PurchasesFile.NAME, SheetsFile.NAME)
    private val numbers = setOf("Price", "Gold", "Earned Income", "Starting Gold", "XP")

    fun files(roster: CharacterRoster = RecordFixture.roster()): Map<String, ByteArray> = mapOf(
        CharactersFile.NAME to CharactersFile.data(roster.characters),
        SessionsFile.NAME to SessionsFile.data(roster.characters),
        PurchasesFile.NAME to PurchasesFile.data(roster.characters),
        SheetsFile.NAME to SheetsFile.data(roster.characters)
    )

    /** What the files alone give for characters the player has added nothing to, or on top of `settings`. */
    fun restored(
        files: Map<String, ByteArray>,
        settings: Map<String, CharacterSettings> = emptyMap()
    ): Map<String, CharacterSettings> {
        val restoring = Restoring(settings.toMutableMap())
        CharactersFile.rows(CSVTable.of(files.getValue(CharactersFile.NAME))).forEach(restoring::take)
        SessionsFile.rows(CSVTable.of(files.getValue(SessionsFile.NAME))).forEach(restoring::take)
        PurchasesFile.rows(CSVTable.of(files.getValue(PurchasesFile.NAME))).forEach(restoring::take)
        SheetsFile.rows(CSVTable.of(files.getValue(SheetsFile.NAME))).forEach(restoring::take)
        return restoring.settings
    }

    private class Restoring(val settings: MutableMap<String, CharacterSettings>) {
        fun take(row: CharactersFile.Row) = change(row.character) { own, currency ->
            row.restored(own, currency).copy(portraitFileName = row.portrait.value.orEmpty())
        }

        fun take(row: SessionsFile.Row) = change(row.character) { own, currency ->
            val key = checkNotNull(row.sessionID.value)
            row.restored(own, key, RecordFixture.sessions.firstOrNull { it.keyWithinCharacter == key }, currency)
        }

        fun take(row: PurchasesFile.Row) = changeWealth(row.character) { wealth, currency ->
            wealth.add(checkNotNull(row.restored(wealth.purchases[row.purchaseID.value], currency)))
        }

        fun take(row: SheetsFile.Row) = changeWealth(row.character) { wealth, currency ->
            val key = checkNotNull(row.sessionID.value)
            val reading = checkNotNull(row.restored(wealth.sheetReadings[key], currency))
            wealth.copy(sheetReadings = wealth.sheetReadings + (key to reading))
        }

        private fun changeWealth(character: Cell<String>, body: (CharacterWealth, Currency) -> CharacterWealth) =
            change(character) { own, currency -> own.copy(wealth = body(own.wealth, currency)) }

        private fun change(character: Cell<String>, body: (CharacterSettings, Currency) -> CharacterSettings) {
            val id = checkNotNull(character.value)
            val currency = if (id == RecordFixture.ZIX) Currency.Credits else Currency.Gold
            settings[id] = body(settings[id] ?: CharacterSettings(), currency)
        }
    }

    /**
     * As a spreadsheet in a country with decimal commas saves them: semicolons, and the apostrophes before a formula
     * taken for its own.
     */
    fun throughASpreadsheet(files: Map<String, ByteArray>): Map<String, ByteArray> = files.mapValues { (_, data) ->
        val rows = CSVText.rows(data).map { it.cells }
        rows.joinToString("\n") { cells ->
            cells.zip(rows.first()).joinToString(";") { (cell, heading) ->
                val text = if (heading in numbers) cell.replace(".", ",") else cell
                "\"" + text.removePrefix("'").replace("\"", "\"\"") + "\""
            }
        }.toByteArray()
    }
}
