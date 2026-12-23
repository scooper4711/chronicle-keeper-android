package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/**
 * Where the demo's free rewards show: Valeria earned a pair of lettered boons and a boon by playing two adventures and
 * a game reward by her reputation with the Horizon Hunters; Captain Oreth Vane has none.
 */
class ClaimPlacesTest {
    @TempDir
    lateinit var base: File

    private val valeria = "123456-2001"
    private val oreth = "123456-702"

    private fun TestScope.demo(lane: CoroutineScope, selected: String): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(selected)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun ScreenFixture.page(): CharacterPageState = assertNotNull(browser.characterPage.page.value)

    private fun ScreenFixture.sessionRow(title: String): AdventureRowState =
        page().adventures.rows(AdventureSort.Date).first { title in it.title }

    @Test
    fun theBoonsSectionListsEveryRewardUnderAReadyToClaimTitle() = storeTest { lane ->
        val boons = demo(lane, valeria).page().boons
        assertEquals(3, boons.claimable.size)
        assertEquals("Ready to Claim (3)", boons.readyTitle)
    }

    @Test
    fun aCharacterWithNothingToClaimHasNoTitleAndNoSparkles() = storeTest { lane ->
        val page = demo(lane, oreth).page()
        assertNull(page.boons.readyTitle)
        assertEquals(emptyList(), page.claimable)
        assertEquals(emptyList(), page.boons.claimable)
        assertEquals(emptyList(), ClaimText.forFaction(page.claimable, "Horizon Hunters"))
        assertEquals(emptyList(), page.adventures.rows(AdventureSort.Date).flatMap { it.claimable })
    }

    @Test
    fun aFactionsTileShowsTheRewardItsReputationEarned() = storeTest { lane ->
        val page = demo(lane, valeria).page()
        val shown = ClaimText.forFaction(page.claimable, "Horizon Hunters")
        assertEquals(listOf("Rugged Mentor (Horizon Hunters)"), shown.map { it.title })
        assertEquals(emptyList(), ClaimText.forFaction(page.claimable, "Envoy's Alliance"))
    }

    @Test
    fun aRowCarriesTheRewardsItsSessionEarned() = storeTest { lane ->
        val screens = demo(lane, valeria)
        assertEquals(
            listOf("Boon A or Boon B"), screens.sessionRow("#6-05").claimable.map { it.title.substringAfterLast(": ") }
        )
        assertEquals(1, screens.sessionRow("#6-09").claimable.size)
        assertEquals(emptyList(), screens.sessionRow("#6-02").claimable)
    }

    @Test
    fun aSessionsPageHasTheReadyToClaimFactLast() = storeTest { lane ->
        val screens = demo(lane, valeria)
        screens.browser.characterPage.openSession(screens.sessionRow("#6-05").sessionId)
        testScheduler.advanceUntilIdle()
        val page = assertIs<SessionPageState.Details>(assertNotNull(screens.browser.characterPage.sessionPage.value))
        val fact = page.session.facts.last()
        assertEquals(SessionFactKind.ReadyToClaim, fact.kind)
        assertEquals("Ready to Claim", fact.kind.label)
        assertEquals(screens.sessionRow("#6-05").claimable, assertIs<FactValue.Rewards>(fact.value).rewards)
    }

    @Test
    fun aSessionThatEarnedNothingHasNoSuchFact() = storeTest { lane ->
        val screens = demo(lane, valeria)
        screens.browser.characterPage.openSession(screens.sessionRow("#6-02").sessionId)
        testScheduler.advanceUntilIdle()
        val page = assertIs<SessionPageState.Details>(assertNotNull(screens.browser.characterPage.sessionPage.value))
        assertEquals(emptyList(), page.session.facts.filter { it.kind == SessionFactKind.ReadyToClaim })
    }
}
