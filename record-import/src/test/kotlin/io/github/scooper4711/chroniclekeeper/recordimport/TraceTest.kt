package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What an import did, value by value, and undoing it. */
class TraceTest {
    /** No import replaces a value yet. A later one will, and its note has both (agreed with the Apple app). */
    @Test
    fun aReplacedValueComesBackUnlessItWasChangedSince() {
        val (old, new) = settings(price = 50, gold = 1) to settings(price = 60, gold = 2)
        val trace = CharacterTrace.between(old, new)
        assertEquals(mapOf("a" to Trace(rope(50), rope(60))), trace.purchases)
        assertEquals(TakeBack(old, emptyList(), emptySet()), TakeBack.of(trace, new) { false })
        assertEquals(TakeBack(old, emptyList(), emptySet()), TakeBack.of(trace, old) { false }, "taken back twice")
        val edited = settings(price = 70, gold = 3)
        assertEquals(TakeBack(edited, listOf("Rope"), setOf("1234#1", "1234#2")), TakeBack.of(trace, edited) { false })
        assertEquals(edited, trace.finished(edited), "what the player changed stays")
    }

    @Test
    fun everyFieldOfATraceIsATable() {
        val fields = CharacterTrace::class.java.declaredFields.count { Map::class.java.isAssignableFrom(it.type) }
        assertTrue(fields > 1)
        assertEquals(fields, RecordTable.all.size)
    }

    private fun settings(price: Long, gold: Long) = CharacterSettings(
        wealth = CharacterWealth(
            earned = mapOf("1234#1" to gold), sheetReadings = mapOf("1234#2" to SheetReading(funds = gold))
        ).add(rope(price))
    )

    private fun rope(price: Long) = ImportFixture.purchase("a", "Rope", price)
}
