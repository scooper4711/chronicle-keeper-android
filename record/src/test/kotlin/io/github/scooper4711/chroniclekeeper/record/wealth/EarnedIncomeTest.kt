package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.store.NumberedSessionFiles
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** Income earned after an adventure and not on its sheet (R5.14): kept with the ledger, one field per adventure. */
class EarnedIncomeTest {
    @TempDir
    lateinit var base: File

    private val session = SessionFactory.session(title = "#6-05: Sample Scenario 5", sessionNumber = 2)

    private fun json(wealth: CharacterWealth): String =
        SavedFormat.json.encodeToString(CharacterWealth.serializer(), wealth)

    // Storage

    /** The first map left out while empty: 0.1.2's files, read and saved again, are the same text. */
    @Test
    fun aLedgerWithoutIncomeIsSavedAsBefore() {
        val folder = File(base, "repository").apply { mkdirs() }
        File(folder, "settings.json").writeText(NumberedSessionFiles.SETTINGS)
        File(folder, "wealth.json").writeText(NumberedSessionFiles.WEALTH)
        val repository = FileCharacterRepository(folder)
        repository.saveSettings(repository.loadSettings())
        assertEquals(NumberedSessionFiles.WEALTH, File(folder, "wealth.json").readText().trimEnd())
        assertFalse("earnedIncome" in json(CharacterWealth(earned = mapOf(WealthFactory.key(1) to 1_400L))))
    }

    @Test
    fun incomeIsSavedAndReadBack() {
        val wealth = CharacterWealth(earnedIncome = mapOf("b" to 250L, "a" to 100L))
        val saved = json(wealth)
        val expected = """
            {
                "earned": {},
                "purchases": {},
                "sheetReadings": {},
                "replays": {},
                "earnedIncome": {
                    "a": 100,
                    "b": 250
                }
            }
        """.trimIndent()
        assertEquals(expected, saved)
        assertEquals(wealth, SavedFormat.json.decodeFromString(CharacterWealth.serializer(), saved))
    }

    @Test
    fun aFileWithoutIncomeReadsAsNone() {
        val text = """{"earned": {}, "purchases": {}, "sheetReadings": {}, "replays": {}}"""
        assertTrue(SavedFormat.json.decodeFromString(CharacterWealth.serializer(), text).earnedIncome.isEmpty())
    }

    // The ledger

    @Test
    fun incomeFollowsTheGoldAndCountsInTheBalance() {
        val wealth = CharacterWealth(
            earned = mapOf(WealthFactory.key(1) to 1_400L), earnedIncome = mapOf(WealthFactory.key(1) to 300L)
        )
        val ledger = WealthLedger(WealthFactory.record(sessions = 2, wealth = wealth))
        assertEquals(listOf("start"), ledger.groups[0].lines.map { it.id })
        assertEquals(listOf("earned", "earnedIncome"), ledger.groups[1].lines.map { it.id })
        assertEquals(listOf(2_900L, 3_200L), ledger.groups[1].lines.map { it.balance })
        assertEquals(3_200L, ledger.balance)
    }

    @Test
    fun anEmptyIncomeFieldCountsAsNothingAndIsntMissingGold() {
        val ledger = WealthLedger(WealthFactory.record(sessions = 2))
        assertEquals(LedgerLine.Entry.EarnedIncome(null), ledger.groups[1].lines[1].entry)
        assertEquals(0L, ledger.groups[1].lines[1].amount)
        assertEquals(2, ledger.adventuresWithoutGold)
    }

    @Test
    fun purchasesOfAnAdventureNoLongerListedGetNoIncomeLine() {
        val wealth = CharacterWealth().add(WealthFactory.purchase("rope", price = 400, after = "gone"))
        val unlisted = WealthLedger(WealthFactory.record(sessions = 1, wealth = wealth)).groups.last()
        assertEquals("unlisted", unlisted.id)
        assertEquals(listOf("purchase-rope"), unlisted.lines.map { it.id })
    }

    @Test
    fun aRepeatThatDoesntCountGetsNoIncomeLine() {
        val wheels = "#6-08: Sample Wheels"
        val sessions = listOf(DuplicateFactory.session(wheels, day = 1), DuplicateFactory.session(wheels, day = 2))
        val groups = WealthLedger(DuplicateFactory.record(sessions)).groups
        assertEquals(
            listOf(listOf("start"), listOf("earned", "earnedIncome"), listOf("earned")),
            groups.map { group -> group.lines.map { it.id } }
        )
    }

    // Moving a session's data

    @Test
    fun incomeFollowsAnUnreportedSheetToItsSession() {
        val sheetKey = UnreportedSheet.key("a")
        val settings = CharacterSettings(
            wealth = CharacterWealth(
                sheetReadings = mapOf(sheetKey to UnreportedFactory.reading()), earnedIncome = mapOf(sheetKey to 500L)
            )
        )
        val adopted = settings.adopt(sheetKey, session, pendingFile = "")
        assertEquals(mapOf(session.keyWithinCharacter to 500L), adopted.wealth.earnedIncome)
    }

    @Test
    fun aMovedSessionTakesItsIncomeAlong() {
        val settings = CharacterSettings(wealth = CharacterWealth(earnedIncome = mapOf("old" to 500L)))
        val taken = settings.takeSession("old")
        val transfer = assertNotNull(taken.transfer)
        assertEquals(500L, transfer.earnedIncome)
        assertTrue(taken.settings.wealth.earnedIncome.isEmpty())
        val filed = taken.settings.file(transfer, session)
        assertEquals(mapOf(session.keyWithinCharacter to 500L), filed.wealth.earnedIncome)
    }

    @Test
    fun filingKeepsTheSessionsOwnIncome() {
        val key = session.keyWithinCharacter
        val settings = CharacterSettings(wealth = CharacterWealth(earnedIncome = mapOf(key to 100L)))
        val filed = settings.file(SheetTransfer(earnedIncome = 500), session)
        assertEquals(mapOf(key to 100L), filed.wealth.earnedIncome)
    }

    /** Without this, a session with only income kept for it would be neither moved nor followed. */
    @Test
    fun aSessionWithOnlyIncomeCountsAsKept() {
        val settings = CharacterSettings(wealth = CharacterWealth(earnedIncome = mapOf("1234#7" to 500L)))
        assertEquals(setOf("1234#7"), settings.reportedSessionKeys)
    }
}
