package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** The "Played As" menu on a session's page (R2.13, `PlayedAsMenu`): its choices, where it shows, and what it keeps. */
class PlayedAsTest {
    @TempDir
    lateinit var base: File

    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val valeria: CharacterRecord = roster.characters.first { it.id == VALERIA }

    /** Valeria's first session: played at level 1, an adventure for levels 7 to 10. */
    private val held = valeria.sessions.first()

    private fun SessionDetailState.playedAs(): PlayedAsState? =
        facts.firstOrNull { it.kind == SessionFactKind.PlayedAs }?.let { assertIs<FactValue.PlayedAsChoice>(it.value) }
            ?.playedAs

    @Test
    fun theMenuOffersTheCharacterAndAPregenOfEachLevelGiven() {
        val menu = PlayedAsState.of(held, listOf(7, 9))
        assertEquals("This character", menu.label)
        assertEquals(
            listOf("This Character", "A Level 7 Pregen", "A Level 9 Pregen"), menu.choices.map { it.text }
        )
        assertEquals(listOf(null, 7, 9), menu.choices.map { it.level })
        assertEquals(listOf(true, false, false), menu.choices.map { it.isChecked })
    }

    /** An even level, offered up to 0.4.0, stays in the menu while it is the chosen one (Stephen, 2026-12-24). */
    @Test
    fun anEvenLevelChosenBeforeIsTheLabelAndTheCheckedChoice() {
        val menu = assertNotNull(SessionDetails.of(held.copy(pregenLevel = 8), valeria).playedAs())
        assertEquals(listOf(null, 7, 8, 9), menu.choices.map { it.level })
        assertEquals("A level 8 pregen", menu.label)
        assertEquals(listOf(8), menu.choices.filter { it.isChecked }.map { it.level })
    }

    @Test
    fun anAdventureForAnEvenLevelAloneHasNoPlayedAs() {
        val summary = "Designed for 2nd-level characters"
        val second = held.copy(session = held.session.copy(adventure = AdventureReference("", "A Title", summary)))
        assertNull(SessionDetails.of(second, valeria).playedAs())
        assertEquals(listOf(null, 2), SessionDetails.of(second.copy(pregenLevel = 2), valeria).playedAs()?.levels())
    }

    private fun PlayedAsState.levels(): List<Int?> = choices.map { it.level }

    @Test
    fun anAdventureWithoutKnownLevelsOffersEveryOddLevel() {
        val unknown = held.copy(session = held.session.copy(adventure = AdventureReference("", "A Title", "")))
        val menu = assertNotNull(SessionDetails.of(unknown, valeria).playedAs())
        assertEquals(listOf(null) + (1..19 step 2), menu.choices.map { it.level })
    }

    @Test
    fun gmCreditAndFirstEditionHaveNoMenu() {
        assertNotNull(SessionDetails.of(held, valeria).playedAs())
        val credit = held.copy(session = held.session.copy(isGameMaster = true))
        assertNull(SessionDetails.of(credit, valeria).playedAs())
        val firstEdition = valeria.copy(summary = valeria.summary.copy(campaign = Campaign.Pathfinder1))
        assertNull(SessionDetails.of(held, firstEdition).playedAs())
    }

    @Test
    fun choosingAPregenIsKeptAndThisCharacterTakesItBack() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.openSession(held.id)
        testScheduler.advanceUntilIdle()
        page.setPregenLevel(VALERIA, held.id, 9)
        testScheduler.advanceUntilIdle()
        val chosen = screens.details()
        assertEquals("A level 9 pregen", chosen.playedAs()?.label)
        // Valeria was 1st level then, so a pregen's Chronicle applies at once (R2.13).
        assertEquals(FactValue.Line("Credited at level 1, played at level 1"), chosen.fact(SessionFactKind.Level))
        assertTrue(chosen.row.level.help.startsWith("Played as a level 9 pregen and given to a 1st-level character"))
        page.setPregenLevel(VALERIA, held.id, null)
        testScheduler.advanceUntilIdle()
        val cleared = screens.details()
        assertEquals("This character", cleared.playedAs()?.label)
        assertEquals(FactValue.Line("Waits for level 7, played at level 1"), cleared.fact(SessionFactKind.Level))
    }

    @Test
    fun aSessionTheStoreDoesntHaveChangesNothing() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.setPregenLevel(VALERIA, "gone", 9)
        page.openSession(held.id)
        testScheduler.advanceUntilIdle()
        assertEquals("This character", screens.details().playedAs()?.label)
    }

    private fun TestScope.demo(lane: CoroutineScope): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(VALERIA)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun ScreenFixture.details(): SessionDetailState =
        assertIs<SessionPageState.Details>(assertNotNull(browser.characterPage.sessionPage.value)).session

    private fun SessionDetailState.fact(kind: SessionFactKind): FactValue = facts.first { it.kind == kind }.value

    private companion object {
        const val VALERIA = "123456-2001"
    }
}
