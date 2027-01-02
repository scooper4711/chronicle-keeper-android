package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import java.io.File
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The Apple app's cases (`scripts/update-record-samples.sh`): the same files, answers and record give the same preview
 * and the same ledger in both apps. Each folder in `cases` is one import into the record of `record.json`.
 */
class SharedImportTest {
    private val json = SavedFormat.json
    private val folder =
        File(checkNotNull(javaClass.getResource("/record-file-samples/import")) { "No samples" }.toURI())

    /** What the app has before each case: a purchase typed by hand, the gold of one session and a Replay. */
    private val record: ImportRecord = ImportTrip().apply {
        have { wealth ->
            val potion = ImportFixture.items.first().purchase(after = "1234#1").withID("typed")
            wealth.copy(earned = mapOf("1234#2" to 500), chronicleNumbers = mapOf("1234#4" to 8))
                .add(potion.addedOn(ImportFixture.now))
        }
    }.record

    @Test
    fun theRecordIsWhatTheSampleShows() {
        val given = read("record.json").jsonObject
        assertEquals(Instant.parse(given.getValue("now").jsonPrimitive.content), ImportFixture.now)
        val summaries = ListSerializer(CharacterSummary.serializer())
        val characters = json.decodeFromJsonElement(summaries, campaignsAsText(given.getValue("summaries")))
        assertEquals(characters, record.summaries)
        val sessions = ListSerializer(PlayedSession.serializer())
        assertEquals(json.decodeFromJsonElement(sessions, campaignsAsText(given.getValue("sessions"))), record.sessions)
        assertEquals(ItemPriceList.fromJson("${given.getValue("items")}").items, ImportFixture.items)
        assertEquals(kept(given.getValue("kept")), record.settings)
    }

    @Test
    fun everyCaseGivesWhatTheSampleShows() {
        assertTrue(cases().size >= 8 && "every-value" in cases(), "${cases()}")
        for (case in cases()) check(case)
    }

    /**
     * The case "every-value" has each value of a session that paizo.com lists. The traces go through their saved form,
     * as in the app.
     */
    @Test
    fun everyCaseCanBeFinishedAndTakenBackFromWhereverItStopped() {
        for (case in cases()) {
            val after = imported(case).afterward
            val saved = json.encodeToString(tracesBetween(record.settings, after))
            for ((number, trace) in json.decodeFromString<Map<String, CharacterTrace>>(saved)) {
                val old = record.settings[number] ?: CharacterSettings()
                checkBothWays(trace, old, after.getValue(number), "$case, $number")
            }
        }
    }

    /** The record is two files, so a stop leaves the ledger without the corrections, or the other way around. */
    private fun checkBothWays(trace: CharacterTrace, old: CharacterSettings, new: CharacterSettings, hint: String) {
        val stops = listOf(old, new, old.copy(wealth = new.wealth), new.copy(wealth = old.wealth))
        for ((place, stop) in stops.withIndex()) {
            assertEquals(new, trace.finished(stop), "$hint, finished from $place")
            assertEquals(TakeBack(old, emptyList(), emptySet()), TakeBack.of(trace, stop) { false }, "$hint, $place")
        }
    }

    private fun check(case: String) {
        val (preview, afterward) = imported(case)
        val expected = read("cases/$case/expected.json").jsonObject
        assertEquals(expected.getValue("preview"), PreviewText.of(preview), case)
        assertEquals(kept(expected.getValue("afterward")), afterward, case)
    }

    private fun cases(): List<String> = checkNotNull(folder.resolve("cases").list()).sorted()

    private data class Imported(val preview: ImportPreview, val afterward: Map<String, CharacterSettings>)

    private fun imported(case: String): Imported {
        val files = checkNotNull(folder.resolve("cases/$case").listFiles()).filter { it.extension == "csv" }
            .sortedBy { it.name }.map { ImportFile(it.name, it.readBytes()) }
        val preview = RecordImport.preview(files, record, ImportFixture.now, answers(case, files))
        return Imported(preview, preview.changes.fold(record) { changed, change -> changed.with(change) }.settings)
    }

    /** The sample names a file where the app has its ID. */
    private fun answers(case: String, files: List<ImportFile>): ImportAnswers {
        val file = folder.resolve("cases/$case/answers.json")
        if (!file.exists()) return ImportAnswers()
        val answers = json.decodeFromString(ImportAnswers.serializer(), file.readText())
        val ids = files.associate { it.name to it.id }
        return answers.copy(files = answers.files.mapKeys { (name, _) -> ids.getValue(name) })
    }

    private fun kept(characters: JsonElement): Map<String, CharacterSettings> =
        characters.jsonObject.mapValues { (_, character) ->
            val (settings, wealth) = listOf("settings", "wealth").map(character.jsonObject::getValue)
            json.decodeFromJsonElement(CharacterSettings.serializer(), settings)
                .copy(wealth = json.decodeFromJsonElement(CharacterWealth.serializer(), wealth))
        }

    private fun read(path: String): JsonElement = json.parseToJsonElement(folder.resolve(path).readText())

    /** The Apple app saves a campaign as an object, {"pathfinder2": {}}, where this app saves its name. */
    private fun campaignsAsText(value: JsonElement): JsonElement = when (value) {
        is JsonArray -> JsonArray(value.map(::campaignsAsText))
        is JsonObject -> JsonObject(
            value.mapValues { (key, inner) ->
                if (key == "campaign") JsonPrimitive(inner.jsonObject.keys.single()) else campaignsAsText(inner)
            }
        )
        else -> value
    }
}
