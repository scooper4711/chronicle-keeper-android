package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * The picker that links a purchase (`AccessLinkPicker`, R5.10), on the demo account: Zix-7's Holo-Skin Drone is
 * linked to his Drift Beacon, and his Laser Pistol to nothing.
 */
class LinkPickerScreenTest {
    @TempDir
    lateinit var base: File

    private val zix = LedgerCharacters.ZIX
    private val pistol = "demo-laserpistol"
    private val drone = "demo-holoskindrone"

    @Test
    fun aClosedPickerShowsNothing() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        assertNull(screens.picker.state.value)
    }

    @Test
    fun theBuyersBoonsComeFirstWithWhatTheyAreUsedFor() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        screens.picker.open(zix, pistol)
        testScheduler.advanceUntilIdle()
        val state = assertNotNull(screens.picker.state.value)
        assertEquals("Link Laser Pistol", state.title)
        assertEquals(
            "Choose what gives Zix-7 this item. Chronicle Keeper doesn't check that it does: you vouch for it.",
            state.note
        )
        val first = state.groups.first()
        assertEquals("Zix-7", first.characterName)
        val beacon = first.rows.single { it.option.title == "Drift Beacon" }
        assertEquals("used for Holo-Skin Drone (Zix-7)", beacon.uses)
        assertEquals(LinkPickerText.TAKEN_HINT, beacon.hint)
        assertNull(state.emptyText)
    }

    @Test
    fun aTakenBoonAsksAndMovingItTakesItFromTheOtherPurchase() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        screens.picker.open(zix, pistol)
        testScheduler.advanceUntilIdle()
        val beacon = beaconOption(screens)
        screens.picker.pick(beacon)
        testScheduler.advanceUntilIdle()
        assertEquals(
            "Drift Beacon is linked to Holo-Skin Drone (Zix-7). A boon covers one purchase. Move it to Laser Pistol?",
            screens.picker.state.value?.moveQuestion
        )
        screens.picker.confirmMove()
        testScheduler.advanceUntilIdle()
        assertNull(screens.picker.state.value)
        val ledger = screens.ledger()
        assertEquals(beacon.link, ledger.purchase(pistol).purchase.accessLink)
        assertNull(ledger.purchase(drone).purchase.accessLink)
    }

    @Test
    fun cancellingTheQuestionLeavesBothPurchasesAsTheyWere() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        screens.picker.open(zix, pistol)
        testScheduler.advanceUntilIdle()
        screens.picker.pick(beaconOption(screens))
        screens.picker.cancelMove()
        testScheduler.advanceUntilIdle()
        assertNull(assertNotNull(screens.picker.state.value).moveQuestion)
        assertNull(screens.ledger().purchase(pistol).purchase.accessLink)
        assertNotNull(screens.ledger().purchase(drone).purchase.accessLink)
    }

    @Test
    fun aChronicleSheetIsLinkedAtOnceAndMayCoverMoreThanOnePurchase() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        screens.picker.open(zix, pistol)
        screens.picker.setKind(AccessLink.Kind.Chronicle)
        testScheduler.advanceUntilIdle()
        val sheet = assertNotNull(screens.picker.state.value).groups.first().rows.first()
        assertNull(sheet.hint)
        screens.picker.pick(sheet.option)
        testScheduler.advanceUntilIdle()
        assertNull(screens.picker.state.value)
        assertEquals(sheet.option.link, screens.ledger().purchase(pistol).purchase.accessLink)
    }

    @Test
    fun aSearchNothingMatchesSaysSo() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        screens.picker.open(zix, pistol)
        screens.picker.setSearch("zzz")
        testScheduler.advanceUntilIdle()
        val state = assertNotNull(screens.picker.state.value)
        assertTrue(state.groups.isEmpty())
        assertEquals("No boons match “zzz”.", state.emptyText)
    }

    @Test
    fun aCampaignWithNothingToLinkSaysSo() {
        assertEquals(
            "No adventures on paizo.com for characters in Pathfinder.",
            LinkPickerText.empty(AccessLink.Kind.Chronicle, " ", "Pathfinder")
        )
    }

    @Test
    fun aPurchaseThatIsGoneClosesThePicker() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        screens.picker.open(zix, pistol)
        testScheduler.advanceUntilIdle()
        screens.ledgerScreen.remove(zix, pistol)
        testScheduler.advanceUntilIdle()
        assertNull(screens.picker.state.value)
    }

    @Test
    fun closingThePickerHidesIt() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, zix)
        screens.picker.open(zix, pistol)
        testScheduler.advanceUntilIdle()
        screens.picker.close()
        testScheduler.advanceUntilIdle()
        assertNull(screens.picker.state.value)
    }

    private fun beaconOption(screens: ScreenFixture) =
        assertNotNull(screens.picker.state.value).groups.first().rows
            .single { it.option.title == "Drift Beacon" }.option

    private val ScreenFixture.picker: LinkPickerScreen
        get() = ledgerScreen.linkPicker
}
