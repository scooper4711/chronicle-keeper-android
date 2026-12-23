package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** The list's search, sort and filters in the browser, with the demo's characters (R3.10). */
class CharacterListScreenTest {
    @TempDir
    lateinit var base: File

    private val valeria = "123456-2001"

    private fun TestScope.demo(
        lane: CoroutineScope,
        setup: ScreenFixture.Setup = ScreenFixture.Setup()
    ): BrowserScreen {
        val screens = ScreenFixture(lane, base, setup)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        return screens.browser
    }

    /** What the sidebar shows once `action` is done and the browser has caught up. */
    private fun TestScope.shown(browser: BrowserScreen, action: () -> Unit): SidebarState {
        action()
        testScheduler.advanceUntilIdle()
        return browser.sidebar.value
    }

    @Test
    fun aHiddenGameLeavesTheOthersAndSaysSomeAreHidden() = storeTest { lane ->
        val browser = demo(lane)
        val sidebar = shown(browser) { browser.setShown(Campaign.Pathfinder2, isShown = false) }
        assertFalse(Campaign.Pathfinder2 in sidebar.sections.map { it.campaign })
        assertEquals(3, sidebar.sections.size)
        assertEquals(ListNote.SomeHidden, sidebar.note)
        assertTrue(sidebar.menu.isNarrowing)
        assertEquals(false, sidebar.menu.games.first { it.campaign == Campaign.Pathfinder2 }.isShown)
    }

    @Test
    fun aSearchThatMatchesNoneSaysSoAndShowAllBringsEveryoneBack() = storeTest { lane ->
        val browser = demo(lane)
        val hidden = shown(browser) {
            browser.setShown(Campaign.Starfinder2, isShown = false)
            browser.search("nobody")
        }
        assertTrue(hidden.sections.isEmpty())
        assertEquals(ListNote.NoMatches, hidden.note)
        val all = shown(browser) { browser.showAllCharacters() }
        assertEquals(8, all.sections.sumOf { it.rows.size })
        assertEquals("", browser.searchText.value)
        assertEquals(ListNote.None, all.note)
        assertFalse(all.menu.isNarrowing)
    }

    @Test
    fun clearingTheFiltersKeepsTheSearch() = storeTest { lane ->
        val browser = demo(lane)
        val sidebar = shown(browser) {
            browser.search("Zen")
            browser.setLowestLevel(10)
            browser.clearFilters()
        }
        assertEquals(listOf("Zenobia Everbright"), sidebar.sections.flatMap { it.rows }.map { it.name })
        assertEquals(ListNote.None, sidebar.note)
    }

    @Test
    fun theSortAndTheLevelsShapeTheList() = storeTest { lane ->
        val browser = demo(lane)
        val sorted = shown(browser) { browser.sortBy(CharacterSort.Name) }
        val pathfinder = sorted.sections.first { it.campaign == Campaign.Pathfinder2 }.rows.map { it.name }
        assertEquals(pathfinder.sortedBy { it.lowercase() }, pathfinder)
        assertEquals(CharacterSort.Name, sorted.menu.sort)
        val levels = shown(browser) { browser.setHighestLevel(1) }
        assertEquals(0 to 1, levels.menu.lowest to levels.menu.highest)
        assertTrue(levels.sections.flatMap { it.rows }.all { it.levelText.startsWith("Lv 1 ") })
    }

    /** As in the Swift: the open character stays open, as someone may be typing in its ledger. */
    @Test
    fun hidingTheOpenCharactersGameKeepsItOpen() = storeTest { lane ->
        val browser = demo(lane)
        val sidebar = shown(browser) {
            browser.select(valeria)
            browser.setShown(Campaign.Pathfinder2, isShown = false)
        }
        assertNull(sidebar.row(valeria))
        assertEquals(DetailState.Character(valeria), browser.detail.value)
    }

    /** Not in the Swift: the demo's choices are its own, so a game hidden there stays shown in the user's list. */
    @Test
    fun theDemoKeepsItsChoicesToItself() = storeTest { lane ->
        val own = MemoryChoiceStore()
        val browser = demo(lane, ScreenFixture.Setup(listChoices = own))
        shown(browser) { browser.setShown(Campaign.Pathfinder2, isShown = false) }
        assertNull(own.text(CharacterListChoices.HIDDEN_GAMES))
    }

    /** Nor its search: what was searched in the demo isn't searched in the user's list. */
    @Test
    fun leavingTheDemoClearsItsSearch() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.search("Zen")
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertEquals("", screens.browser.searchText.value)
    }

    /** Its folds too: a fresh set for each demo, the same one while it lasts, and none of them the user's. */
    @Test
    fun eachDemoHasFoldsOfItsOwn() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        testScheduler.advanceUntilIdle()
        assertNull(screens.browser.demoFolds.value)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        val first = assertNotNull(screens.browser.demoFolds.value)
        first.setFolded(Folds.sectionKey("boons"), isFolded = true)
        assertSame(first, screens.browser.demoFolds.value)
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertNull(screens.browser.demoFolds.value)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertFalse(assertNotNull(screens.browser.demoFolds.value).isFolded(Folds.sectionKey("boons")))
    }
}
