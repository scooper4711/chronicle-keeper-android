package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.io.TempDir

/** The selected character's page, made from the demo account, and what the user does on it. */
class CharacterPageScreenTest {
    @TempDir
    lateinit var base: File

    private val valeria = "123456-2001"

    private fun TestScope.demo(lane: CoroutineScope, selected: String? = valeria): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(selected)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun ScreenFixture.pageNow(): CharacterPageState = assertNotNull(browser.characterPage.page.value)

    @Test
    fun thePageIsTheSelectedCharactersRecord() = storeTest { lane ->
        val screens = demo(lane)
        val record = screens.session.store.value.roster.value.characters.first { it.id == valeria }
        val page = screens.pageNow()
        assertEquals(valeria, page.id)
        assertEquals(record.name, page.name)
        assertEquals("Pathfinder Society (2nd Edition) \u00B7 $valeria", page.subtitle)
        assertEquals(BrowserText.levelLine(record.level), page.levelText)
        assertEquals(record.level.fractionIntoLevel, page.progress)
        assertEquals(record.level.level + 1, page.nextLevel)
        assertEquals(BrowserText.initials(record.name), page.initials)
        assertNull(page.unreported)
        assertEquals(SheetState.Empty(""), page.sheet)
    }

    @Test
    fun noPageWithoutASelectionOrForANumberNoCharacterHas() = storeTest { lane ->
        val screens = demo(lane, selected = null)
        assertNull(screens.browser.characterPage.page.value)
        screens.browser.select("123456-2999")
        testScheduler.advanceUntilIdle()
        assertNull(screens.browser.characterPage.page.value)
        screens.browser.select("123456-2002")
        testScheduler.advanceUntilIdle()
        assertEquals("123456-2002", screens.pageNow().id)
        assertEquals("Includes 1 session paizo.com doesn't have yet", screens.pageNow().unreported)
    }

    @Test
    fun aChangeArrivingAfterTheDemoEndsLeavesTheUsersOwnStoreAlone() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        // As a page that goes saves its field, and its notes' last pause, after Leave the Demo.
        screens.app.leaveDemo()
        page.useSheetLink(valeria, "https://pathbuilder2e.com/sheet/1")
        page.editNotes(valeria, "A made-up note")
        page.flushNotes()
        page.setStartingLevel(valeria, 3)
        testScheduler.advanceUntilIdle()
        val own = screens.session.store.value
        assertFalse(screens.browser.isDemo.value)
        assertNull(own.allSettings.value[valeria])
    }

    @Test
    fun theReputationShowsEachFactionWithItsStatusAndFameWithNone() = storeTest { lane ->
        val reputation = assertNotNull(demo(lane).pageNow().reputation)
        assertTrue(reputation.hasStatuses)
        assertNull(reputation.emptyNote)
        val envoys = reputation.tiles[0]
        val mark = FactionMark.Initials("EA")
        val expected = ReputationTileState("14", "Envoy's Alliance", "Ignored", "6 more to Liked", mark)
        assertEquals(expected, envoys)
        assertEquals("Liked", reputation.tiles[1].status)
        val fame = reputation.tiles.last()
        assertEquals(ReputationTileState("41", "Fame", "", "", FactionMark.Fame), fame)
        assertEquals(3, reputation.tiles.size)
    }

    @Test
    fun aCharacterWithoutFactionsStillHasItsFameAndOneWithNothingHasANote() = storeTest { lane ->
        val screens = demo(lane, selected = "123456-2003")
        assertEquals(listOf("Fame"), assertNotNull(screens.pageNow().reputation).tiles.map { it.name })
        val none = CharacterSummary("123456-1", Campaign.Pathfinder2, "Sample Hero", emptyList(), emptyList())
        val empty = ReputationState.of(none, CampaignRules(Campaign.Pathfinder2))
        assertEquals(ReputationState.EMPTY_NOTE, empty.emptyNote)
        assertEquals(emptyList(), empty.tiles)
    }

    @Test
    fun theCampaignDecidesWhatThePageHas() = storeTest { lane ->
        val starfinder2 = demo(lane, selected = "123456-701").pageNow()
        assertNull(starfinder2.reputation)
        assertTrue(starfinder2.hasLedger)
        val pathfinder1 = demo(lane, selected = "123456-1301").pageNow()
        assertFalse(pathfinder1.hasLedger)
        assertFalse(assertNotNull(pathfinder1.reputation).hasStatuses)
        assertEquals(listOf(1), pathfinder1.settings.startingLevels)
        assertFalse(pathfinder1.settings.showsStartingLevel)
        val pathfinder2 = demo(lane).pageNow()
        assertEquals(listOf(1, 3, 5, 7), pathfinder2.settings.startingLevels)
        assertTrue(pathfinder2.settings.showsStartingLevel)
        assertEquals(listOf(Track.Normal, Track.Slow), SettingsFormState.tracks)
    }

    @Test
    fun theStartingLevelAndTheDefaultTrackAreSaved() = storeTest { lane ->
        val screens = demo(lane)
        val before = screens.pageNow().levelText
        screens.browser.characterPage.setStartingLevel(valeria, 3)
        screens.browser.characterPage.setDefaultTrack(valeria, Track.Slow)
        testScheduler.advanceUntilIdle()
        val page = screens.pageNow()
        assertEquals(3, page.settings.startingLevel)
        assertEquals(Track.Slow, page.settings.defaultTrack)
        assertTrue(page.levelText != before, "${page.levelText} after $before")
        assertEquals(3, screens.session.store.value.settings(valeria).startingLevel)
    }

    @Test
    fun theNotesAreSavedOncetheUserPauses() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.editNotes(valeria, "Sample")
        page.editNotes(valeria, "Sample notes")
        testScheduler.runCurrent()
        testScheduler.advanceTimeBy(NotesSaver.QUIET_MILLIS - 1)
        testScheduler.runCurrent()
        assertEquals("", screens.pageNow().settings.notes.replace("Sample", ""))
        assertTrue(screens.pageNow().settings.notes != "Sample notes")
        testScheduler.advanceTimeBy(1)
        testScheduler.runCurrent()
        assertEquals("Sample notes", screens.pageNow().settings.notes)
    }

    @Test
    fun flushingSavesTheNotesAtOnce() = storeTest { lane ->
        val screens = demo(lane)
        screens.browser.characterPage.editNotes(valeria, "Left in a hurry")
        screens.browser.characterPage.flushNotes()
        testScheduler.runCurrent()
        assertEquals("Left in a hurry", screens.pageNow().settings.notes)
    }

    @Test
    fun aLinkIsTheSheetUntilItIsRemoved() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.useSheetLink(valeria, "https://pathbuilder2e.com/sheet/1")
        testScheduler.advanceUntilIdle()
        assertEquals(
            SheetState.Link("https://pathbuilder2e.com/sheet/1", "Pathbuilder", canOpen = true), screens.pageNow().sheet
        )
        page.useSheetLink(valeria, "file:///storage/emulated/0/hero.json")
        testScheduler.advanceUntilIdle()
        assertEquals(false, (screens.pageNow().sheet as SheetState.Link).canOpen)
        page.removeSheetLink(valeria)
        testScheduler.advanceUntilIdle()
        assertEquals(SheetState.Empty(""), screens.pageNow().sheet)
    }

    @Test
    fun aFileIsKeptAtOnceWhenThereIsNoneAndAsksBeforeItIsReplacedOrRemoved() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.chooseSheetFile(valeria, "Hero.pdf", "%PDF-1.4 one".toByteArray())
        testScheduler.advanceUntilIdle()
        val first = (screens.pageNow().sheet as SheetState.Stored).file
        assertEquals("Hero.pdf", first.name)
        assertNull(page.pending.value)
        page.chooseSheetFile(valeria, "Other.json", "{}".toByteArray())
        testScheduler.advanceUntilIdle()
        assertEquals(valeria, page.pending.value?.characterId)
        assertEquals("Replace the Character Sheet?", page.pending.value?.change?.title)
        assertEquals("Hero.pdf", (screens.pageNow().sheet as SheetState.Stored).file.name)
        page.cancel()
        assertNull(page.pending.value)
        page.chooseSheetFile(valeria, "Other.json", "{}".toByteArray())
        testScheduler.advanceUntilIdle()
        page.confirm()
        testScheduler.advanceUntilIdle()
        assertEquals("Other.json", (screens.pageNow().sheet as SheetState.Stored).file.name)
        assertNull(page.pending.value)
        page.proposeSheetRemoval(valeria)
        testScheduler.advanceUntilIdle()
        assertEquals("Remove the Character Sheet?", page.pending.value?.change?.title)
        page.confirm()
        testScheduler.advanceUntilIdle()
        assertEquals(SheetState.Empty(""), screens.pageNow().sheet)
    }

    @Test
    fun aLinkTypedWhileAFileIsKeptDoesNotReplaceIt() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        page.chooseSheetFile(valeria, "Hero.pdf", "%PDF-1.4 one".toByteArray())
        testScheduler.advanceUntilIdle()
        page.useSheetLink(valeria, "https://example.com/hero")
        testScheduler.advanceUntilIdle()
        assertTrue(screens.pageNow().sheet is SheetState.Stored)
    }

    @Test
    fun aSheetThatIsNeitherAPdfNorAnExportShowsAnError() = storeTest { lane ->
        val screens = demo(lane)
        screens.browser.characterPage.chooseSheetFile(valeria, "Hero.docx", ByteArray(1))
        testScheduler.advanceUntilIdle()
        assertEquals(SheetState.Empty(""), screens.pageNow().sheet)
        assertEquals(
            "Keeping the character sheet Hero.docx failed: it is neither a PDF nor a Foundry export (JSON)",
            screens.session.store.value.errorMessage.value
        )
    }

    @Test
    fun aDemoPortraitIsSavedApartFromTheUsersAndRemoved() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        assertEquals(File(base, DEMO_PORTRAITS), screens.browser.portraits.value.folder)
        page.savePortrait(valeria, byteArrayOf(1, 2, 3))
        testScheduler.advanceUntilIdle()
        val name = screens.pageNow().portraitFileName
        assertTrue(name.startsWith("$valeria-") && name.endsWith(".png"), name)
        assertTrue(File(File(base, DEMO_PORTRAITS), name).exists())
        assertFalse(File(base, "Portraits").exists())
        page.removePortrait(valeria)
        testScheduler.advanceUntilIdle()
        assertEquals("", screens.pageNow().portraitFileName)
        assertFalse(File(File(base, DEMO_PORTRAITS), name).exists())
    }

    @Test
    fun theDemosPicturesAreClearedWhenItStartsAgainAndTheUsersAreShownAfterIt() = storeTest { lane ->
        val screens = demo(lane)
        screens.browser.characterPage.savePortrait(valeria, byteArrayOf(1, 2, 3))
        testScheduler.advanceUntilIdle()
        val name = screens.pageNow().portraitFileName
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(File(base, "Portraits"), screens.browser.portraits.value.folder)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(File(base, DEMO_PORTRAITS), screens.browser.portraits.value.folder)
        assertFalse(File(File(base, DEMO_PORTRAITS), name).exists())
    }

    @Test
    fun aPictureThatCantBeReadShowsInTheStatusBar() = storeTest { lane ->
        val screens = demo(lane)
        screens.browser.characterPage.reportFailure(PageFailure.NotAnImage, valeria)
        testScheduler.advanceUntilIdle()
        assertEquals(
            StatusLine.Failed("Saving the portrait for $valeria failed: the file isn't an image"),
            screens.browser.status.value
        )
    }
}
