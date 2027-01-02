package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.jsonObject

/**
 * The Apple app's samples (`scripts/update-record-samples.sh`): what one app saves, the other reads. A failure here
 * means that files people have saved read differently.
 */
class SharedSampleTest {
    private fun sample(path: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/record-file-samples/$path")) { "No sample $path" }
            .use { it.readBytes() }

    private val fromAppleApp: Map<String, CharacterSettings> by lazy {
        val json = SavedFormat.json
        json.parseToJsonElement(sample("expected.json").decodeToString()).jsonObject.mapValues { (_, character) ->
            val (settings, wealth) = listOf("settings", "wealth").map(character.jsonObject::getValue)
            json.decodeFromJsonElement(CharacterSettings.serializer(), settings)
                .copy(wealth = json.decodeFromJsonElement(CharacterWealth.serializer(), wealth))
        }
    }

    @Test
    fun theFixtureIsWhatTheAppleAppExpects() = assertEquals(fromAppleApp, RecordFixture.settings)

    @Test
    fun aBackupIsWrittenAsTheSampleShows() {
        val files = BackupTrip.files()
        for ((name, data) in files) assertEquals(sample("backup/$name").decodeToString(), data.decodeToString(), name)
        for ((name, data) in BackupTrip.throughASpreadsheet(files)) {
            assertContentEquals(sample("through-a-spreadsheet/$name"), data, name)
        }
        val counts = BackupFile.Counts(characters = 2, sessions = 6, purchases = 4, files = 5)
        val about = BackupFile("1.6.0", RecordFixture.savedAt, counts)
        // The app's name is the only difference between the two apps' files.
        val expected = sample("backup/backup.csv").decodeToString()
            .replace("Chronicle Keeper,", "Chronicle Keeper for Android,")
        assertEquals(expected, about.data().decodeToString())
    }

    @Test
    fun bothSamplesAreReadAsTheSame() {
        for (folder in listOf("backup", "through-a-spreadsheet")) {
            val files = BackupTrip.names.associateWith { sample("$folder/$it") }
            assertEquals(fromAppleApp, BackupTrip.restored(files), folder)
        }
    }

    @Test
    fun theAppleAppsBackupSaysWhatItIs() {
        val about = BackupFile.of(CSVTable.of(sample("backup/backup.csv")))
        assertEquals(BackupFile("1.6.0", RecordFixture.savedAt, BackupFile.Counts(2, 6, 4, 5)), about)
    }

    /** Lines as players write them, also ones that can't be read. */
    @Test
    fun aHandMadeFileIsReadAsTheSampleShows() {
        val rows = PurchasesFile.rows(CSVTable.of(sample("by-hand/purchases.csv"))).map { row ->
            mapOf(
                "row" to "${row.number}", "character" to text(row.character), "item" to text(row.item),
                "price" to text(row.price), "quantity" to text(row.quantity), "boughtAfter" to text(row.boughtAfter),
                "soldAfter" to text(row.soldAfter), "level" to text(row.level)
            )
        }
        val expected = SavedFormat.json.decodeFromString(
            ListSerializer(MapSerializer(String.serializer(), String.serializer())),
            sample("by-hand/purchases-expected.json").decodeToString()
        )
        assertEquals(expected.size, rows.size)
        expected.map(::withLimits).zip(rows).forEach { (one, other) -> assertEquals(one, other) }
    }

    /** A price below zero can't be read (`Limits`). The samples at this pin are from before the Apple app's limits. */
    private fun withLimits(row: Map<String, String>): Map<String, String> =
        if (row["price"] == "value: -1") row + ("price" to "unreadable: -1") else row

    private fun text(cell: Cell<*>): String = when (cell) {
        Cell.Missing -> "missing"
        Cell.Empty -> "empty"
        is Cell.Ambiguous -> "ambiguous: ${cell.text}"
        is Cell.Unreadable -> "unreadable: ${cell.text}"
        is Cell.Value -> (cell.value as? LedgerPlace)?.let(::text) ?: "value: ${cell.value}"
    }

    private fun text(place: LedgerPlace): String = when (place) {
        LedgerPlace.Start -> "start"
        is LedgerPlace.Chronicle -> "chronicle: ${place.number}"
        is LedgerPlace.Adventure -> "adventure: ${place.code}"
        is LedgerPlace.Day -> "day: ${place.day}"
    }
}
