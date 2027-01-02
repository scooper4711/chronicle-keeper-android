package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals

/** A session that only an import made, taken back: it goes, unless the player did something with it. */
class TakeBackTest {
    private val key = "unreported/import-a-0000002"
    private val before = CharacterSettings(notes = "Mine")
    private val reading = SheetReading(code = "7-01", origin = SheetReading.SPREADSHEET)
    private val potion = ImportFixture.purchase("import-a-0000003", "Potion", 400).movedTo(key, soldAfter = key)
    private val after = before.copy(
        wealth = CharacterWealth(sheetReadings = mapOf(key to reading), earned = mapOf(key to 2000)).add(potion)
    )
    private val trace = CharacterTrace.between(before, after)

    @Test
    fun aSessionOfTheImportGoes() {
        assertEquals(TakeBack(before, emptyList(), emptySet()), takenBack(after))
    }

    /** The name a catalog gives an adventure later isn't the player's change. */
    @Test
    fun aNameLookedUpSinceDoesNotKeepIt() {
        val named = after.with { it.copy(sheetReadings = mapOf(key to reading.copy(title = "A", levels = LEVELS))) }
        assertEquals(TakeBack(before, emptyList(), emptySet()), takenBack(named))
    }

    @Test
    fun aValueTypedForItKeepsIt() {
        val typed = listOf<(CharacterWealth) -> CharacterWealth>(
            { it.copy(earned = mapOf(key to 2100)) },
            { it.copy(earnedIncome = mapOf(key to 5)) },
            { it.copy(replays = mapOf(key to true)) },
            { it.copy(pregenLevels = mapOf(key to 3)) },
            { it.copy(chronicleNumbers = mapOf(key to 9)) },
            { it.copy(creditTimings = mapOf(key to "whenPlayed")) }
        )
        for (change in typed) checkItStays(after.with(change))
        checkItStays(after.copy(overrides = mapOf(key to SessionOverride(xp = 2.0))))
    }

    @Test
    fun itsSheetOrAPurchaseAfterItKeepsIt() {
        checkItStays(after.with { it.copy(sheetReadings = mapOf(key to reading.copy(funds = 2000))) })
        val rope = ImportFixture.purchase("later", "Rope", 50).movedTo(key, soldAfter = null)
        checkItStays(after.with { it.add(rope) })
        val expected = after.with { it.copy(purchases = emptyMap()) }
        assertEquals(TakeBack(expected, emptyList(), setOf(key)), TakeBack.of(trace, after) { it == key }, "its PDF")
    }

    @Test
    fun whatThePlayerDeletedIsDone() {
        assertEquals(TakeBack(before, emptyList(), emptySet()), takenBack(before))
    }

    @Test
    fun aReportedSessionIsSetAsideAndItsPurchasesFollowed() {
        val moved = after.with {
            CharacterWealth(
                sheetReadings = mapOf("1234#9" to SheetReading(pendingFile = "$NUMBER/import-a-0000002")),
                earned = mapOf("1234#9" to 2000)
            ).add(potion.movedTo("1234#9", soldAfter = "1234#9"))
        }
        val aside = mapOf(NUMBER to trace).withReportedAside(mapOf(NUMBER to moved)) { number, id -> "$number/$id" }
        assertEquals(listOf(ReportedImport(NUMBER, "1234#9")), aside.reported)
        val taken = TakeBack.of(aside.traces.getValue(NUMBER), moved) { false }
        assertEquals(moved.with { it.copy(purchases = emptyMap()) }, taken.settings)
        assertEquals(emptyList(), taken.changedPurchases)
        assertEquals(moved, aside.traces.getValue(NUMBER).finished(moved), "finishing brings no second session")
    }

    /** The report named another of the player's characters: the purchases stayed in the first one's ledger. */
    @Test
    fun onAnotherCharacterThePurchasesStay() {
        val left = after.with { it.copy(sheetReadings = emptyMap(), earned = emptyMap()) }
        val other = CharacterSettings(
            wealth = CharacterWealth(
                sheetReadings = mapOf("1234#9" to SheetReading(pendingFile = "$NUMBER/import-a-0000002"))
            )
        )
        val aside = mapOf(NUMBER to trace)
            .withReportedAside(mapOf(NUMBER to left, OTHER to other)) { number, id -> "$number/$id" }
        assertEquals(listOf(ReportedImport(OTHER, "1234#9")), aside.reported)
        val taken = TakeBack.of(aside.traces.getValue(NUMBER), left) { false }
        assertEquals(TakeBack(before, emptyList(), emptySet()), taken)
    }

    /** Deleted by the player, and reported by nobody. */
    @Test
    fun aDeletedSessionIsNotSetAside() {
        val aside = mapOf(NUMBER to trace).withReportedAside(mapOf(NUMBER to before)) { number, id -> "$number/$id" }
        assertEquals(TracesAside(mapOf(NUMBER to trace), emptyList()), aside)
    }

    /** The session stays with everything it has; the import's own purchase goes. */
    private fun checkItStays(used: CharacterSettings) {
        val expected = used.with { it.copy(purchases = it.purchases - potion.id) }
        assertEquals(TakeBack(expected, emptyList(), setOf(key)), takenBack(used))
    }

    private fun takenBack(settings: CharacterSettings) = TakeBack.of(trace, settings) { false }

    private fun CharacterSettings.with(change: (CharacterWealth) -> CharacterWealth) = copy(wealth = change(wealth))

    private companion object {
        const val NUMBER = "123456-2001"
        const val OTHER = "123456-2002"
        val LEVELS = LevelRange(1, 4)
    }
}
