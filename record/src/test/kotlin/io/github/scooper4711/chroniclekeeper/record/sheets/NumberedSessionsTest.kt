package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A session number paizo.com writes with commas read as 0 in 0.1.2 and earlier (Apple #116), so what the user kept
 * for it is filed under "777#0". Finding it without the store, which `NumberedSessionTest` uses.
 */
class NumberedSessionsTest {
    private val oldKey = "777#0"
    private val newKey = "777#1234567"

    private fun heros(number: Int, title: String = "#6-05: Sample Scenario 5"): PlayedSession =
        SessionFactory.session(title = title, sessionNumber = number, eventCode = "777")

    private fun hero(settings: CharacterSettings, listed: List<PlayedSession> = listOf(heros(1_234_567))) =
        CharacterRoster(
            UnreportedFactory.characters, listOf(SessionFactory.session()) + listed,
            mapOf(UnreportedFactory.HERO to settings)
        ).characters.first { it.id == UnreportedFactory.HERO }

    private fun kept(wealth: CharacterWealth) = CharacterSettings(wealth = wealth)

    private fun find(record: CharacterRecord): List<String> =
        NumberedSessions.find(record).map { "${it.from} > ${it.session.keyWithinCharacter}" }

    @Test
    fun onlyALongNumberHadAKeyAtZero() {
        for ((number, hadOne) in listOf(0 to false, 999 to false, 1_000 to true, 1_234_567 to true)) {
            assertEquals(hadOne, heros(number).keyReadAsZero == oldKey, "$number")
        }
    }

    @Test
    fun aSheetGoldACorrectionAReplayOrAPurchaseAfterItIsSomethingKept() {
        val purchase = Purchase(id = "potion", name = "Potion", unitPrice = 50, boughtAfter = oldKey)
        val everyKind = listOf(
            kept(CharacterWealth(sheetReadings = mapOf(oldKey to SheetReading()))),
            kept(CharacterWealth(earned = mapOf(oldKey to 900L))),
            CharacterSettings(overrides = mapOf(oldKey to SessionOverride(track = Track.Slow))),
            kept(CharacterWealth(replays = mapOf(oldKey to true))),
            kept(CharacterWealth(purchases = mapOf("potion" to purchase)))
        )
        for (settings in everyKind) {
            assertEquals(listOf("$oldKey > $newKey"), find(hero(settings)), "$settings")
        }
    }

    @Test
    fun nothingKeptAtZeroFindsNothing() {
        assertTrue(find(hero(CharacterSettings())).isEmpty())
    }

    @Test
    fun theRosterAloneNamesTheSessionWithNothingKept() {
        val found = NumberedSessions.readAsZero(hero(CharacterSettings()))
        assertEquals(listOf(NumberedSession(oldKey, heros(1_234_567))), found)
    }

    @Test
    fun twoLongNumbersInOneEventOrOneListedAtZeroFindNothing() {
        val settings = kept(CharacterWealth(earned = mapOf(oldKey to 900L)))
        val two = listOf(heros(1_234_567), heros(1_234_568, "#6-06: Another"))
        assertTrue(find(hero(settings, two)).isEmpty())
        assertTrue(find(hero(settings, listOf(heros(0), heros(1_234_567, "#6-06: Another")))).isEmpty())
    }

    @Test
    fun aFullNumberThatHasDataOfItsOwnFindsNothing() {
        val settings = kept(CharacterWealth(earned = mapOf(oldKey to 900L, newKey to 10L)))
        assertTrue(find(hero(settings)).isEmpty())
    }

    @Test
    fun aShortNumberInTheSameEventDoesNotCount() {
        val settings = kept(CharacterWealth(earned = mapOf(oldKey to 900L)))
        val found = find(hero(settings, listOf(heros(1_234_567), heros(2, "#6-06: Another"))))
        assertEquals(listOf("$oldKey > $newKey"), found)
    }

    @Test
    fun filingTakesEverythingAndThePurchasesAfterIt() {
        val session = heros(1_234_567)
        val potion = Purchase(id = "potion", name = "Potion", unitPrice = 50, boughtAfter = oldKey)
        val before = CharacterSettings(
            wealth = CharacterWealth(
                earned = mapOf(oldKey to 900L),
                sheetReadings = mapOf(oldKey to UnreportedFactory.reading()),
                replays = mapOf(oldKey to true),
                purchases = mapOf("potion" to potion)
            ),
            overrides = mapOf(oldKey to SessionOverride(track = Track.Slow), "$oldKey#Sample Hero" to SessionOverride())
        )
        val after = before.filedUnderFullNumber(NumberedSession(oldKey, session))
        assertEquals(900L, after.wealth.earned[newKey])
        assertEquals("6-05", after.wealth.sheetReadings[newKey]?.code)
        assertEquals(true, after.wealth.replays[newKey])
        assertEquals(Track.Slow, after.overrideFor(session)?.track)
        assertEquals(newKey, after.wealth.purchases["potion"]?.boughtAfter)
        assertTrue((after.overrides.keys + after.wealth.earned.keys).none { it.startsWith(oldKey) })
        assertNull(after.wealth.sheetReadings[oldKey])
    }
}
