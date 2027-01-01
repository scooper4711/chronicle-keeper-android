package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.adopt
import io.github.scooper4711.chroniclekeeper.record.wealth.file
import io.github.scooper4711.chroniclekeeper.record.wealth.reportedSessionKeys
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSession
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The Chronicle number a player typed: what it does to a character's history, and where it is kept. */
class KnownChronicleNumberTest {
    private val day = SessionFactory.defaultDate
    private val pathfinder = ProgressCalculator(Campaign.Pathfinder2)

    /** Two sessions of one day. Without numbers the lower one counts first (#54). */
    private val higher = SessionFactory.session(
        title = "#6-10: Higher", date = day, sessionNumber = 7,
        summary = "A Pathfinder Society Scenario designed for 2nd- through 5th-level characters"
    )
    private val lower = SessionFactory.session(title = "#6-11: Lower", date = day, sessionNumber = 8)
    private val earlier = SessionFactory.session(
        title = SessionFactory.scenarioTitle(1), date = day.minus(Duration.ofDays(1)), sessionNumber = 1
    )

    private fun settings(vararg numbers: Pair<PlayedSession, Int>) = CharacterSettings(
        wealth = CharacterWealth(chronicleNumbers = numbers.associate { it.first.keyWithinCharacter to it.second })
    )

    private fun List<SessionProgress>.sessionNumbers() = map { it.session.sessionNumber }

    // History

    @Test
    fun everyChronicleIsCountedOldestFirst() {
        val history = pathfinder.history(listOf(lower, higher, earlier), CharacterSettings())
        assertEquals(listOf(7, 8, 1), history.sessionNumbers())
        assertEquals(listOf<Int?>(3, 2, 1), history.map { it.chronicleNumber })
        assertTrue(history.all { it.knownNumber == null && it.countedAfterNumber == null })
    }

    @Test
    fun knownNumbersSettleTheDayAndTheSessionKnowsWhy() {
        val history = pathfinder.history(listOf(lower, higher, earlier), settings(higher to 2, lower to 3))
        assertEquals(listOf(8, 7, 1), history.sessionNumbers())
        assertEquals(listOf(2, null, null), history.map { it.countedAfterNumber })
        assertEquals(listOf<Int?>(3, 2, 1), history.map { it.chronicleNumber })
    }

    @Test
    fun aNumberNeverBeatsTheDate() {
        val history = pathfinder.history(listOf(lower, earlier), settings(lower to 1, earlier to 9))
        assertEquals(listOf(8, 1), history.sessionNumbers())
        assertEquals(listOf<Int?>(1, 9), history.map { it.chronicleNumber })
    }

    @Test
    fun sessionsWithoutADateAreOneDay() {
        val first = SessionFactory.session(title = "#6-10: First", date = null, sessionNumber = 3)
        val second = SessionFactory.session(title = "#6-11: Second", date = null, sessionNumber = 4)
        val sessions = listOf(second, first)
        assertEquals(listOf(4, 3), pathfinder.history(sessions, CharacterSettings()).sessionNumbers())
        assertEquals(listOf(3, 4), pathfinder.history(sessions, settings(first to 2, second to 1)).sessionNumbers())
    }

    @Test
    fun aRepeatHasNoNumberUntilAReplayCoversIt() {
        val again = SessionFactory.session(
            title = SessionFactory.scenarioTitle(1), date = day.plus(Duration.ofDays(1)), sessionNumber = 9
        )
        val replayed = CharacterSettings(wealth = CharacterWealth(replays = mapOf(again.keyWithinCharacter to true)))
        val sessions = listOf(again, lower, earlier)
        assertEquals(listOf(null, 2, 1), pathfinder.history(sessions, CharacterSettings()).map { it.chronicleNumber })
        assertEquals(listOf<Int?>(3, 2, 1), pathfinder.history(sessions, replayed).map { it.chronicleNumber })
    }

    /** Without a number somebody typed, no session has moved and the count is 1, 2, 3. */
    @Test
    fun withoutTypedNumbersNoDemoSessionMoves() {
        val account = DemoAccount.snapshot()
        val roster = CharacterRoster(account.characters, account.sessions, emptyMap())
        assertTrue(roster.characters.isNotEmpty())
        for (record in roster.characters) {
            assertTrue(record.sessions.all { it.countedAfterNumber == null })
            val counted = record.sessions.reversed().mapNotNull { it.chronicleNumber }
            assertEquals((1..counted.size).toList(), counted)
        }
    }

    // Storage

    @Test
    fun aLedgerWithoutNumbersIsSavedAsBefore() {
        val saved = SavedFormat.json.encodeToString(CharacterWealth.serializer(), CharacterWealth())
        assertFalse("chronicleNumbers" in saved)
    }

    @Test
    fun aNumberIsSavedAndReadBack() {
        val wealth = settings(lower to 12).wealth
        val saved = SavedFormat.json.encodeToString(CharacterWealth.serializer(), wealth)
        assertEquals(wealth, SavedFormat.json.decodeFromString(CharacterWealth.serializer(), saved))
    }

    @Test
    fun aNumberNoChronicleCanHaveReadsAsNone() {
        val saved = """{"earned":{},"purchases":{},"chronicleNumbers":{"a":0,"b":-3,"c":1000,"d":999}}"""
        val read = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), saved)
        assertEquals(mapOf("d" to 999), read.chronicleNumbers)
    }

    // A session filed elsewhere

    @Test
    fun aMovedSessionTakesItsNumberAlong() {
        val old = settings(lower to 5)
        assertEquals(setOf(lower.keyWithinCharacter), old.reportedSessionKeys)
        val taken = old.takeSession(lower.keyWithinCharacter)
        val transfer = assertNotNull(taken.transfer)
        assertEquals(5, transfer.chronicleNumber)
        assertTrue(taken.settings.wealth.chronicleNumbers.isEmpty())
        val filed = CharacterSettings().file(transfer, lower)
        assertEquals(mapOf(lower.keyWithinCharacter to 5), filed.wealth.chronicleNumbers)
    }

    private fun withSheet(number: Int, settings: CharacterSettings = CharacterSettings()): CharacterSettings {
        val wealth = settings.wealth
        return settings.copy(
            wealth = wealth.copy(
                sheetReadings = wealth.sheetReadings + (sheetKey to SheetReading()),
                chronicleNumbers = wealth.chronicleNumbers + (sheetKey to number)
            )
        )
    }

    private val sheetKey = UnreportedSheet.key("sheet")

    @Test
    fun anUnreportedSheetTakesItsNumberToItsSession() {
        val adopted = withSheet(number = 5).adopt(sheetKey, lower, pendingFile = "")
        assertEquals(mapOf(lower.keyWithinCharacter to 5), adopted.wealth.chronicleNumbers)
    }

    @Test
    fun aNumberTheSessionHasStays() {
        val adopted = withSheet(number = 5, settings(lower to 6)).adopt(sheetKey, lower, pendingFile = "")
        assertEquals(mapOf(lower.keyWithinCharacter to 6), adopted.wealth.chronicleNumbers)
    }
}
