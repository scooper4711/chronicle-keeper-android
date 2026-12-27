package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.demiplane.DemiplaneSheet
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitError
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** The portrait from a character's Demiplane sheet, with Demiplane's answers made up. */
class DemiplanePortraitTest {
    @TempDir
    lateinit var base: File

    /** The sheets asked for, and what each is answered with. */
    private val asked = mutableListOf<String>()
    private var answer: suspend () -> ByteArray? = { byteArrayOf(1, 2, 3) }

    private val pictures = DemiplanePictures { sheet: DemiplaneSheet ->
        asked += sheet.address
        answer()
    }

    private fun TestScope.signedIn(lane: CoroutineScope): ScreenFixture {
        val screens = ScreenFixture(
            lane, base,
            ScreenFixture.Setup(credentials = InMemoryCredentialStore(sampleCredentials), demiplane = pictures)
        )
        testScheduler.advanceUntilIdle()
        screens.browser.refresh()
        testScheduler.advanceUntilIdle()
        screens.browser.select(screens.hero)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private val ScreenFixture.hero: String
        get() = session.store.value.roster.value.characters.first().id

    private val ScreenFixture.offer: DemiplaneOffer?
        get() = browser.characterPage.demiplane.offer.value

    private val ScreenFixture.portrait: String
        get() = session.store.value.settings(hero).portraitFileName

    private fun TestScope.link(screens: ScreenFixture, link: String) {
        screens.browser.characterPage.useSheetLink(screens.hero, link)
        testScheduler.advanceUntilIdle()
    }

    private fun TestScope.use(screens: ScreenFixture) {
        screens.browser.characterPage.demiplane.use(screens.hero)
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun onlyADemiplaneSheetIsOfferedAndALinkAloneAsksNobody() = storeTest { lane ->
        val screens = signedIn(lane)
        assertNull(screens.offer)
        link(screens, "https://pathbuilder2e.com/launch.html?build=123456")
        assertNull(screens.offer)
        use(screens)
        link(screens, "$SHEET?tab=feats")
        assertEquals(DemiplaneOffer(screens.hero, isReading = false), screens.offer)
        assertEquals(emptyList(), asked)
        screens.browser.select(null)
        testScheduler.advanceUntilIdle()
        assertNull(screens.offer)
    }

    @Test
    fun aDemiplanePortraitIsSaved() = storeTest { lane ->
        val screens = signedIn(lane)
        link(screens, "$SHEET?tab=feats")
        use(screens)
        assertEquals(listOf(SHEET), asked)
        assertContentEquals(byteArrayOf(1, 2, 3), File(File(base, "Portraits"), screens.portrait).readBytes())
    }

    @Test
    fun aSecondTapWaitsForTheFirstPicture() = storeTest { lane ->
        val screens = signedIn(lane)
        val gate = CompletableDeferred<ByteArray?>()
        answer = { gate.await() }
        link(screens, SHEET)
        use(screens)
        assertEquals(DemiplaneOffer(screens.hero, isReading = true), screens.offer)
        use(screens)
        assertEquals(1, asked.size)
        gate.complete(byteArrayOf(1))
        testScheduler.advanceUntilIdle()
        assertEquals(DemiplaneOffer(screens.hero, isReading = false), screens.offer)
        use(screens)
        assertEquals(2, asked.size)
    }

    @Test
    fun aFailedDemiplaneReadReportsTheError() = storeTest { lane ->
        val screens = signedIn(lane)
        link(screens, SHEET)
        use(screens)
        val kept = screens.portrait
        answer = { throw PortraitError("Reading the Demiplane portrait", "Demiplane answered with HTTP 403") }
        use(screens)
        val said = "Reading the Demiplane portrait failed: Demiplane answered with HTTP 403"
        assertEquals(StatusLine.Failed(said), screens.browser.status.value)
        assertEquals(kept, screens.portrait)
        assertEquals(DemiplaneOffer(screens.hero, isReading = false), screens.offer)
    }

    @Test
    fun anAnswerThatIsNoPictureSaysSo() = storeTest { lane ->
        val screens = signedIn(lane)
        answer = { null }
        link(screens, SHEET)
        use(screens)
        assertEquals(
            StatusLine.Failed("Saving the portrait for ${screens.hero} failed: the file isn't an image"),
            screens.browser.status.value
        )
        assertEquals("", screens.portrait)
    }

    @Test
    fun theDemoOffersNoneAndAsksNobody() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(demiplane = pictures))
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(screens.hero)
        link(screens, SHEET)
        assertEquals(SHEET, screens.session.store.value.settings(screens.hero).characterSheetLink)
        assertNull(screens.offer)
        use(screens)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aPictureThatComesAfterSigningOutIsDropped() = storeTest { lane ->
        val screens = signedIn(lane)
        val gate = CompletableDeferred<ByteArray?>()
        answer = { gate.await() }
        link(screens, SHEET)
        use(screens)
        screens.app.signOut()
        testScheduler.advanceUntilIdle()
        gate.complete(byteArrayOf(1))
        testScheduler.advanceUntilIdle()
        assertEquals(1, asked.size)
        assertEquals(emptyList(), File(base, "Portraits").list().orEmpty().toList())
    }

    @Test
    fun aPictureIsDroppedWhenTheLinkNamesAnotherSheetByThen() = storeTest { lane ->
        val screens = signedIn(lane)
        useWhileTheLinkBecomes(OTHER_SHEET, screens)
        assertEquals(listOf(SHEET), asked)
        assertEquals("", screens.portrait)
        assertEquals(DemiplaneOffer(screens.hero, isReading = false), screens.offer)
    }

    @Test
    fun aPictureIsKeptWhenTheLinkStillNamesTheSameSheet() = storeTest { lane ->
        val screens = signedIn(lane)
        useWhileTheLinkBecomes("$SHEET?tab=feats", screens)
        assertContentEquals(byteArrayOf(1), File(File(base, "Portraits"), screens.portrait).readBytes())
    }

    /** Asks for `SHEET`'s portrait, and changes the character's link before Demiplane answers. */
    private fun TestScope.useWhileTheLinkBecomes(changed: String, screens: ScreenFixture) {
        val gate = CompletableDeferred<ByteArray?>()
        answer = { gate.await() }
        link(screens, SHEET)
        use(screens)
        link(screens, changed)
        gate.complete(byteArrayOf(1))
        testScheduler.advanceUntilIdle()
    }

    private companion object {
        const val SHEET =
            "https://app.demiplane.com/nexus/pathfinder2e/character-sheet/00000000-1111-4222-8333-444444444444"
        const val OTHER_SHEET =
            "https://app.demiplane.com/nexus/pathfinder2e/character-sheet/00000000-1111-4222-8333-555555555555"
    }
}
