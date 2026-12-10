package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.SerializationException

/** A reading's source, which the port extends with the value the user typed. */
class SheetReadingTest {
    private fun read(text: String): SheetReading = SavedFormat.json.decodeFromString(SheetReading.serializer(), text)

    @Test
    fun aNewReadingIsTypedAndEmpty() {
        val reading = SheetReading()
        assertEquals(SheetReading.Source.Typed, reading.source)
        assertTrue(reading.isEmpty)
        assertFalse(reading.copy(eventCode = "1234").isEmpty)
    }

    @Test
    fun aReadingSavedWithEachSourceReadsBackWithIt() {
        val names = mapOf(
            SheetReading.Source.PdfText to "pdfText",
            SheetReading.Source.Recognized to "recognized",
            SheetReading.Source.Typed to "typed"
        )
        assertEquals(SheetReading.Source.entries.toSet(), names.keys)
        for ((source, name) in names) {
            val reading = SheetReading(xp = 4.0, source = source)
            val saved = SavedFormat.json.encodeToString(SheetReading.serializer(), reading)
            assertTrue(saved.contains("\"source\": \"$name\""), "saved form of $source")
            assertEquals(source, read(saved).source, "read back $source")
        }
    }

    @Test
    fun aFileSavedBeforeTheTypedSourceStillReads() {
        val older = read("""{"source": "pdfText", "clearedWarnings": ["xp:4.0"], "xp": 4, "code": "6-04"}""")
        assertEquals(SheetReading.Source.PdfText, older.source)
        assertEquals(setOf("xp:4.0"), older.clearedWarnings)
        assertEquals(SheetReading.Source.Recognized, read("""{"source": "recognized"}""").source)
    }

    @Test
    fun aSourceThisBuildDoesNotKnowIsRefusedLikeEveryOtherUnknownValue() {
        assertFailsWith<SerializationException> { read("""{"source": "hologram"}""") }
    }
}
