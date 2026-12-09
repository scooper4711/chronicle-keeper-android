package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException

/** What the ledger's saved types read and refuse; the files themselves are checked by `SavedFormatTest`. */
class LedgerSavedFormatTest {
    private fun text(name: String): String =
        checkNotNull(javaClass.getResource("/saved-format/0.1/$name.json")) { "No saved file $name" }.readText()

    private fun refusesAnUnknownKey(name: String, serializer: KSerializer<*>) {
        val newer = text(name).replaceFirst("{", "{\n    \"newest\": 1,")
        assertFailsWith<SerializationException>(name) { SavedFormat.json.decodeFromString(serializer, newer) }
    }

    @Test
    fun aFileWithAKeyThisVersionDoesntKnowIsRefusedForEveryLedgerType() {
        refusesAnUnknownKey("Purchase", Purchase.serializer())
        refusesAnUnknownKey("AccessLink", AccessLink.serializer())
        refusesAnUnknownKey("SheetReading", SheetReading.serializer())
        refusesAnUnknownKey("CharacterWealth", CharacterWealth.serializer())
    }

    @Test
    fun aPurchaseSavedWithoutADateGetsTheDistantPastAndKeepsIt() {
        val json = """{"id":"x","name":"Sample Sword","unitPrice":5}"""
        val purchase = SavedFormat.json.decodeFromString(Purchase.serializer(), json)
        assertEquals(Purchase.DISTANT_PAST, purchase.addedAt)
        val saved = SavedFormat.json.encodeToString(Purchase.serializer(), purchase)
        assertEquals(purchase, SavedFormat.json.decodeFromString(Purchase.serializer(), saved))
        assertEquals(Instant.parse("0001-01-01T00:00:00Z"), Purchase.DISTANT_PAST)
    }

    @Test
    fun aPurchaseWithoutOptionalsReadsWithNullsAndDefaults() {
        val purchase = SavedFormat.json.decodeFromString(Purchase.serializer(), text("Purchase.without-optionals"))
        assertNull(purchase.soldAfter)
        assertNull(purchase.accessLink)
        assertEquals(3_000_000_000L, purchase.unitPrice)
    }

    @Test
    fun aSheetReadingWithoutOptionalsIsEmptyAndTrustsThePdfText() {
        val reading = SavedFormat.json.decodeFromString(
            SheetReading.serializer(), text("SheetReading.without-optionals")
        )
        assertEquals(SheetReading(), reading)
        assertEquals(SheetReading.Source.PdfText, reading.source)
        assertEquals(true, reading.isEmpty)
        assertEquals(false, reading.copy(funds = 1).isEmpty)
    }

    @Test
    fun aLedgerWithNothingEnteredIsSavedAsEmptyMaps() {
        val wealth = SavedFormat.json.decodeFromString(
            CharacterWealth.serializer(), text("CharacterWealth.without-optionals")
        )
        assertEquals(CharacterWealth(), wealth)
        assertNull(wealth.startingFunds)
    }

    @Test
    fun aLedgerIsSavedWithItsKeysInOrderWhateverOrderTheyWereAddedIn() {
        val saved = SavedFormat.json.encodeToString(
            CharacterWealth.serializer(), CharacterWealth(earned = mapOf("b" to 1L, "a" to 2L))
        )
        assertEquals(true, saved.indexOf("\"a\": 2") < saved.indexOf("\"b\": 1"))
    }
}
