package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** "Who can play...?" on the demo account: opening it, asking, picking, and the character it hands the browser. */
class AdventureFinderScreenTest {
    @TempDir
    lateinit var base: File

    private fun TestScope.demo(lane: CoroutineScope): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun TestScope.settle() = testScheduler.advanceUntilIdle()

    @Test
    fun theFinderShowsNothingUntilItIsOpenedAndNothingAfterItIsClosed() = storeTest { lane ->
        val finder = demo(lane).browser.finder
        assertFalse(finder.state.value.isOpen)
        finder.open()
        settle()
        assertTrue(finder.state.value.isOpen)
        assertTrue(finder.state.value.matches.isNotEmpty())
        finder.close()
        settle()
        assertEquals(AdventureFinderState(), finder.state.value)
    }

    @Test
    fun theTextAndTheCampaignNarrowTheListAndOpeningAgainStartsAfresh() = storeTest { lane ->
        val finder = demo(lane).browser.finder
        finder.open()
        finder.setText("hollow")
        finder.setCampaign(Campaign.Starfinder2)
        settle()
        assertEquals(listOf("SFS2 #1-06: The Hollow Moon"), finder.state.value.matches.map { it.title })
        assertEquals(FinderQuestion("hollow", Campaign.Starfinder2), finder.state.value.question)
        finder.close()
        finder.open()
        settle()
        assertEquals(FinderQuestion(), finder.state.value.question)
    }

    @Test
    fun theQuestionAndTheChoiceStayWhereTheyAreWhileTheFinderStaysOpen() = storeTest { lane ->
        val finder = demo(lane).browser.finder
        finder.open()
        finder.setText("6-09")
        settle()
        val id = finder.state.value.matches.single().id
        finder.choose(id)
        settle()
        assertEquals("#6-09: Tides of the Glass Sea", finder.state.value.title)
        finder.chooseOther()
        settle()
        assertNull(finder.state.value.chosen)
        assertEquals("6-09", finder.state.value.question.text)
    }

    @Test
    fun choosingACandidateSelectsThatCharacterInTheBrowserAndClosesTheFinder() = storeTest { lane ->
        val screens = demo(lane)
        val finder = screens.browser.finder
        finder.open()
        finder.setText("6-05")
        settle()
        finder.choose(finder.state.value.matches.single().id)
        settle()
        val morrow = assertNotNull(finder.state.value.chosen).canPlay.first { it.character.name == "Morrow Ashgrove" }
        finder.choose(morrow)
        settle()
        assertEquals(morrow.character.id, screens.browser.sidebar.value.selected)
        assertFalse(finder.state.value.isOpen)
    }

    @Test
    fun aNewAccountFindsTheFinderClosed() = storeTest { lane ->
        val screens = demo(lane)
        screens.browser.finder.open()
        settle()
        screens.app.leaveDemo()
        settle()
        screens.app.startDemo()
        settle()
        assertFalse(screens.browser.finder.state.value.isOpen)
    }
}
