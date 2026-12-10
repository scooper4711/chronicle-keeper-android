package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.accountStub
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.jupiter.api.io.TempDir

/** The ID card's state: the player's number from the character numbers, the sheet's title, what the browser shows. */
class CardStateTest {
    @TempDir
    lateinit var base: File

    private fun roster(vararg numbers: String) = CharacterRoster(
        numbers.map { CharacterSummary(it, Campaign.Pathfinder2, "Sample Hero", emptyList(), emptyList()) },
        emptyList()
    )

    @Test
    fun oneCharactersNumberGivesThePlayersNumber() {
        assertEquals("123456", PlayerNumber.of(roster("123456-2001")))
    }

    @Test
    fun severalCharactersOfOnePlayerGiveThePlayersNumber() {
        assertEquals("123456", PlayerNumber.of(roster("123456-2001", "123456-2002", "123456-701")))
    }

    @Test
    fun noCharacterGivesNoNumber() {
        assertNull(PlayerNumber.of(roster()))
    }

    @Test
    fun twoPlayersNumbersGiveNoNumber() {
        assertNull(PlayerNumber.of(roster("123456-2001", "123457-2001")))
    }

    @Test
    fun aNumberWithoutADashOrWithoutDigitsGivesNoNumber() {
        assertNull(PlayerNumber.of(roster("1234562001")))
        assertNull(PlayerNumber.of(roster("-2001")))
        assertNull(PlayerNumber.of(roster("A. Player-2001")))
        assertNull(PlayerNumber.of(roster("١٢٣-2001")))
    }

    @Test
    fun theSheetsTitleNamesTheCardOrFallsBackToOrganizedPlay() {
        assertEquals("Your Venture-Captain Card", CardState(title = "Venture-Captain").sheetTitle)
        assertEquals("Your Organized Play Card", CardState(title = "Organized Play").sheetTitle)
        assertEquals("Your Organized Play Card", CardState().sheetTitle)
    }

    @Test
    fun aStateIsTheSameForTheSameBytesAndAnotherForNewOnes() {
        val bytes = byteArrayOf(1, 2, 3)
        val state = CardState(bytes, "Organized Play", "123456")
        assertEquals(state, CardState(bytes, "Organized Play", "123456"))
        assertEquals(state.hashCode(), CardState(bytes, "Organized Play", "123456").hashCode())
        assertNotEquals(state, CardState(bytes.copyOf(), "Organized Play", "123456"))
        assertNotEquals(state, CardState(bytes, "Venture-Captain", "123456"))
        assertNotEquals(state, CardState(bytes, "Organized Play", null))
        assertNotEquals<Any?>(state, "not a state")
        assertEquals(CardState(), CardState())
    }

    @Test
    fun theBrowserShowsTheStoresCardWithItsTitleAndThePlayersNumber() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup())
        testScheduler.advanceUntilIdle()
        val card = screens.browser.card.value
        val store = screens.session.liveStore
        assertEquals(store.cardPDF.value, assertNotNull(card.pdf))
        assertEquals(store.cardTitle.value, card.title)
        assertEquals(PlayerNumber.of(store.roster.value), card.playerNumber)
        assertNotNull(card.playerNumber)
    }

    @Test
    fun theDemoHasNoCardAndTheBrowserSaysSo() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup(accountStub()))
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        val card = screens.browser.card.value
        assertNull(card.pdf)
        assertEquals("Your Organized Play Card", card.sheetTitle)
        assertEquals("123456", card.playerNumber)
    }
}
