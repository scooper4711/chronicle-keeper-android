package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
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

    /** Valeria's newest session but one: played at level 1, an adventure for levels 3 to 6. */
    private val held = valeria.sessions[1]

    private fun SessionDetailState.playedAs(): PlayedAsState? =
        facts.firstOrNull { it.kind == SessionFactKind.PlayedAs }?.let { assertIs<FactValue.PlayedAsChoice>(it.value) }
            ?.playedAs

    /** The menu of a session as the record works it out, with this level marked. */
    private fun playedAs(
        session: PlayedSession,
        marked: Int? = null,
        campaign: Campaign = Campaign.Pathfinder2
    ): PlayedAsState? {
        val marks = marked?.let { mapOf(session.keyWithinCharacter to it) }.orEmpty()
        val settings = CharacterSettings(wealth = CharacterWealth(pregenLevels = marks))
        val progress = ProgressCalculator(campaign).history(listOf(session), settings).single()
        return SessionDetails.of(progress, valeria).playedAs()
    }

    @Test
    fun theMenuOffersTheCharacterAndAPregenOfEachLevelGiven() {
        val menu = assertNotNull(PlayedAsState.of(held))
        assertEquals("This character", menu.label)
        assertEquals(
            listOf("This Character", "A Level 3 Pregen", "A Level 5 Pregen"), menu.choices.map { it.text }
        )
        assertEquals(listOf(null, 3, 5), menu.choices.map { it.level })
        assertEquals(listOf(true, false, false), menu.choices.map { it.isChecked })
    }

    /** A level without a pregen, offered up to 0.4.0, stays in the menu while it is the chosen one. */
    @Test
    fun aLevelWithoutAPregenChosenBeforeIsTheLabelAndTheCheckedChoice() {
        val menu = assertNotNull(playedAs(held.session, marked = 4))
        assertEquals(listOf(null, 3, 4, 5), menu.choices.map { it.level })
        assertEquals("A level 4 pregen", menu.label)
        assertEquals(listOf(4), menu.choices.filter { it.isChecked }.map { it.level })
    }

    /** Valeria's newest session is an adventure for levels 7 to 10, and there are no pregens above level 5. */
    @Test
    fun anAdventureAboveThePregensHasNoPlayedAs() {
        val high = valeria.sessions.first()
        assertNull(SessionDetails.of(high, valeria).playedAs())
        assertEquals(listOf(null, 8), playedAs(high.session, marked = 8)?.levels())
    }

    private fun PlayedAsState.levels(): List<Int?> = choices.map { it.level }

    @Test
    fun anAdventureWithoutKnownLevelsOffersEveryPregen() {
        val unknown = held.session.copy(adventure = AdventureReference("", "A Title", ""))
        val menu = assertNotNull(playedAs(unknown))
        assertEquals(listOf(null, 1, 3, 5), menu.choices.map { it.level })
    }

    @Test
    fun gmCreditAndFirstEditionHaveNoMenu() {
        assertNotNull(SessionDetails.of(held, valeria).playedAs())
        assertNull(playedAs(held.session.copy(isGameMaster = true)))
        assertNull(playedAs(held.session, campaign = Campaign.Pathfinder1))
    }

    @Test
    fun choosingAPregenIsKeptAndThisCharacterTakesItBack() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.openSession(held.id)
        testScheduler.advanceUntilIdle()
        page.setPregenLevel(VALERIA, held.id, 5)
        testScheduler.advanceUntilIdle()
        val chosen = screens.details()
        assertEquals("A level 5 pregen", chosen.playedAs()?.label)
        // Valeria was 1st level then, so a pregen's Chronicle applies at once (R2.13).
        assertEquals(FactValue.Line("Credited at level 1, played at level 1"), chosen.fact(SessionFactKind.Level))
        assertTrue(chosen.row.level.help.startsWith("Played as a level 5 pregen and given to a 1st-level character"))
        page.setPregenLevel(VALERIA, held.id, null)
        testScheduler.advanceUntilIdle()
        val cleared = screens.details()
        assertEquals("This character", cleared.playedAs()?.label)
        assertEquals(FactValue.Line("Waits for level 3, played at level 1"), cleared.fact(SessionFactKind.Level))
    }

    @Test
    fun aSessionTheStoreDoesntHaveChangesNothing() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.setPregenLevel(VALERIA, "gone", 5)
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
