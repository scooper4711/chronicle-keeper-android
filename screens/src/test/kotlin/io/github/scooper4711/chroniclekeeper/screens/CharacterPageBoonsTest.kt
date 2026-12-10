package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** The boons on the page of a demo character, followed from the store. */
class CharacterPageBoonsTest {
    @TempDir
    lateinit var base: File

    private fun TestScope.demo(lane: CoroutineScope, selected: String): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(selected)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun ScreenFixture.boons(): BoonsState = assertNotNull(browser.characterPage.page.value).boons

    @Test
    fun theDemosBoonsAreSavedWithTheirPdfsAndTheLibraryNote() = storeTest { lane ->
        val boons = demo(lane, "123456-2001").boons()
        assertEquals("Boons (2)", boons.title)
        assertEquals("Wayfinder", boons.rows.first().name)
        boons.rows.forEach { assertIs<BoonStatus.Saved>(it.status, it.name) }
        assertEquals(BoonsState.LIBRARY_NOTE, boons.libraryNote)
    }

    @Test
    fun aBoonPaizoComWillNotHandOverIsUnavailableAndShowsThePurchaseItCovers() = storeTest { lane ->
        val row = demo(lane, "123456-701").boons().rows.single()
        assertEquals(BoonStatus.Unavailable, row.status)
        assertEquals("Used for Holo-Skin Drone (Zix-7)", row.usedFor)
    }

    @Test
    fun aCharacterWithoutBoonsHasTheNote() = storeTest { lane ->
        val boons = demo(lane, "123456-2003").boons()
        assertEquals(BoonsState.EMPTY_NOTE, boons.emptyNote)
    }
}
