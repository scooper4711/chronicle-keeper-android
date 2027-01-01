package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** A Chronicle's number on the session's page and in the table, and what becomes of one that is typed. */
class ChronicleNumberStateTest {
    @TempDir
    lateinit var base: File

    private val formats = DayFormats.standard(Locale.US, ZoneOffset.UTC)
    private val counted = "Counted by the app. If your Chronicle has another number, type it here."

    /** The demo's character with these numbers typed, by the session's place in the list (0 is the newest). */
    private fun record(id: String, numbers: Map<Int, Int> = emptyMap()): CharacterRecord {
        val plain = recordWith(id, DemoWealth.settings)
        val typed = numbers.mapKeys { (place, _) -> plain.sessions[place].session.keyWithinCharacter }
        val wealth = plain.settings.wealth.copy(chronicleNumbers = typed)
        return recordWith(id, DemoWealth.settings + (id to plain.settings.copy(wealth = wealth)))
    }

    private fun recordWith(id: String, settings: Map<String, CharacterSettings>): CharacterRecord {
        val account = DemoAccount.snapshot()
        return CharacterRoster(account.characters, account.sessions, settings).characters.first { it.id == id }
    }

    private fun CharacterRecord.number(place: Int) = ChronicleNumberState.of(sessions[place], this)

    private fun CharacterRecord.row(place: Int) = AdventureRowState.of(sessions[place], this)

    // What the page says

    @Test
    fun aCountedNumberIsTheGrayOneAndSaysThatTheAppCountedIt() {
        val oldest = record(VALERIA).number(OLDEST)
        assertNull(oldest.known)
        assertEquals("1", oldest.counted)
        assertEquals(counted, oldest.note(formats))
    }

    @Test
    fun aTypedNumberNeedsNoWords() {
        val typed = record(VALERIA, mapOf(OLDEST to 47)).number(OLDEST)
        assertEquals(47, typed.known)
        assertEquals("", typed.note(formats))
    }

    @Test
    fun aRepeatSaysThatItHasNoChronicleOfItsOwn() {
        val repeat = record(PIP).number(1)
        assertEquals("None", repeat.counted)
        assertEquals("A session that doesn't count has no Chronicle of its own.", repeat.note(formats))
    }

    @Test
    fun aSessionPutBehindAnotherByTheNumbersSaysSo() {
        val valeria = record(VALERIA)
        val moved = valeria.sessions[0].copy(knownNumber = 7, chronicleNumber = 7, countedAfterNumber = 6)
        assertEquals(
            "Counted after Chronicle 6 of the same day, because of their numbers.",
            ChronicleNumberState.of(moved, valeria).note(formats)
        )
    }

    @Test
    fun oneNumberTypedForSeveralChroniclesNamesTheOthers() {
        val two = record(VALERIA, mapOf(OLDEST to 5, OLDEST - 1 to 5))
        val day = SessionDateText.day(two.sessions[OLDEST].date, formats)
        assertEquals("Also the number of #6-02: The Lantern Fair ($day).", two.number(OLDEST - 1).note(formats))

        val three = record(VALERIA, mapOf(OLDEST to 5, OLDEST - 1 to 5, OLDEST - 2 to 5))
        assertEquals(1, three.number(OLDEST).note(formats).split(" and ").size - 1)

        val four = record(VALERIA, mapOf(OLDEST to 5, OLDEST - 1 to 5, OLDEST - 2 to 5, OLDEST - 3 to 5))
        val note = four.number(OLDEST).note(formats)
        assertTrue(note.contains("), and ") && note.endsWith(")."), note)
    }

    /** Two sessions that earned no Chronicle don't share a number. */
    @Test
    fun noNumberIsNotTheSameNumber() {
        val pip = record(PIP)
        val none = pip.sessions.map { it.copy(chronicleNumber = null, knownNumber = null) }
        val note = ChronicleNumberState.of(none.first(), pip.copy(sessions = none)).note(formats)
        assertEquals("A session that doesn't count has no Chronicle of its own.", note)
    }

    // What the table says

    @Test
    fun theColumnHasTheNumberOrADashAndTalkBackHearsWhatItIs() {
        val row = record(VALERIA, mapOf(OLDEST to 47)).row(OLDEST)
        assertEquals("47" to "Chronicle number 47", row.number to row.numberLabel)
        val none = record(PIP).row(1)
        assertEquals("\u2013" to "No Chronicle number", none.number to none.numberLabel)
    }

    @Test
    fun whereThereIsNoColumnTheSmallLineStartsWithIt() {
        val row = record(VALERIA).row(OLDEST)
        assertNull(row.status(formats))
        assertEquals("Chronicle 1", row.statusWithNumber(formats))
        val repeat = record(PIP).row(1)
        assertEquals(repeat.status(formats), repeat.statusWithNumber(formats))
        val both = record(PIP, mapOf(1 to 3)).row(1)
        assertEquals("Chronicle 3 \u00B7 ${both.status(formats)}", both.statusWithNumber(formats))
    }

    // Typing

    @Test
    fun theFieldShowsATypedNumberOnly() {
        assertEquals("47", ChronicleNumberEntry.shown(47))
        assertEquals("", ChronicleNumberEntry.shown(null))
    }

    @Test
    fun aNumberAChronicleCanHaveIsSaved() {
        assertEquals(TypedOutcome.Saved(1, "1"), ChronicleNumberEntry.commit("1", null))
        assertEquals(TypedOutcome.Saved(999, "999"), ChronicleNumberEntry.commit(" 999 ", 47))
        assertEquals(TypedOutcome.Saved(7, "7"), ChronicleNumberEntry.commit("007", null))
    }

    @Test
    fun anythingElseIsRefusedAndTheFieldShowsWhatItHad() {
        for (typed in listOf("0", "1000", "-3", "4.5", "seven", "99999999999")) {
            assertEquals(TypedOutcome.Refused("47"), ChronicleNumberEntry.commit(typed, 47), typed)
            assertEquals(TypedOutcome.Refused(""), ChronicleNumberEntry.commit(typed, null), typed)
        }
        assertEquals("Type a whole number from 1 to 999.", ChronicleNumberText.REFUSED)
    }

    @Test
    fun anEmptiedFieldClearsAndTheSameTextChangesNothing() {
        assertEquals(TypedOutcome.Cleared, ChronicleNumberEntry.commit(" ", 47))
        assertEquals(TypedOutcome.Unchanged, ChronicleNumberEntry.commit("47 ", 47))
        assertEquals(TypedOutcome.Unchanged, ChronicleNumberEntry.commit("", null))
    }

    // Keeping it

    @Test
    fun aTypedNumberIsKeptTheCountGoesOnFromItAndEmptyingItCountsAgain() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        val sessions = record(VALERIA).sessions
        page.openSession(sessions[OLDEST].id)
        page.setChronicleNumber(VALERIA, sessions[OLDEST].id, 47)
        testScheduler.advanceUntilIdle()
        assertEquals(47, screens.openNumber().known)
        assertEquals("48", screens.numberInTable(OLDEST - 1))

        page.setChronicleNumber(VALERIA, sessions[OLDEST].id, null)
        testScheduler.advanceUntilIdle()
        assertEquals(null to "1", screens.openNumber().let { it.known to it.counted })
        assertEquals("2", screens.numberInTable(OLDEST - 1))
    }

    @Test
    fun aSessionTheStoreDoesntHaveKeepsNoNumber() = storeTest { lane ->
        val screens = demo(lane)
        screens.browser.characterPage.setChronicleNumber(VALERIA, "gone", 47)
        testScheduler.advanceUntilIdle()
        assertEquals("1", screens.numberInTable(OLDEST))
    }

    private fun TestScope.demo(lane: CoroutineScope): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(VALERIA)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun ScreenFixture.openNumber(): ChronicleNumberState {
        val page = assertIs<SessionPageState.Details>(assertNotNull(browser.characterPage.sessionPage.value))
        val fact = page.session.facts.first { it.kind == SessionFactKind.ChronicleNumber }
        return assertIs<FactValue.NumberField>(fact.value).number
    }

    private fun ScreenFixture.numberInTable(place: Int): String =
        assertNotNull(browser.characterPage.page.value).adventures.rows(AdventureSort.Date)[place].number

    private companion object {
        const val VALERIA = "123456-2001"
        const val PIP = "123456-2002"

        /** The place of Valeria's first session in her list of seven. */
        const val OLDEST = 6
    }
}
