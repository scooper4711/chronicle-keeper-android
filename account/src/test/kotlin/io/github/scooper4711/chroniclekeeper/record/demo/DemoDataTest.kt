package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private const val VALERIA = "123456-2001"
private const val PIP = "123456-2002"
private const val MORROW = "123456-2003"
private const val ZIX = "123456-701"

class DemoDataTest {
    @Test
    fun theLockedDemoBoonHasNoPDFAndTheOthersDo() = runTest {
        val source = DemoBoons.Source { _ -> byteArrayOf(1) }
        val pdfs = DemoBoons.boons.associate { it.name to source.pdf(it) }
        assertEquals(setOf("Drift Beacon"), pdfs.filterValues { it == null }.keys)
        assertEquals(3, pdfs.values.count { it != null })
    }

    @Test
    fun demoLedgersHaveTheirPurchasesAndGold() {
        val settings = DemoWealth.settings
        assertEquals(setOf(VALERIA, PIP, MORROW, ZIX), settings.keys)
        val valeria = settings.getValue(VALERIA).wealth
        assertEquals(5, valeria.purchases.size)
        assertEquals(5, valeria.earned.size)
        assertNotNull(valeria.sheetReadings[DemoChronicles.SESSION_KEY])
        assertEquals(1, settings.getValue(PIP).wealth.earned.size)
        assertEquals(3, settings.getValue(ZIX).wealth.purchases.size)
        assertEquals(mapOf("90013#13" to "atOnce"), settings.getValue(MORROW).wealth.creditTimings)
    }

    @Test
    fun theDemoDroneIsUncommonAndLinkedToTheBeacon() {
        val drone = DemoWealth.settings.getValue(ZIX).wealth.purchases.values.first { it.name == "Holo-Skin Drone" }
        assertEquals(Rarity.Uncommon, drone.rarity)
        val link = assertNotNull(drone.accessLink)
        assertEquals("Zix-7's boon Drift Beacon", link.sourceDescription)
        assertTrue(DemoBoons.boons.any { it.id == link.sourceID })
    }

    @Test
    fun theDemoSheetBelongsToTheNewestSessionOfTheFirstCharacter() {
        val snapshot = DemoAccount.snapshot()
        val roster = CharacterRoster(snapshot.characters, snapshot.sessions)
        val newest = roster.characters.first().sessions.first()
        assertEquals(DemoChronicles.SESSION_KEY, newest.session.keyWithinCharacter)
    }

    @Test
    fun theDemoOffersAreTheEightFreeRewards() {
        val offers: List<RewardOffer> = DemoRewards.offers
        assertEquals(8, offers.size)
        assertEquals(3, offers.count { it.kind == RewardOffer.Kind.ChronicleBoon })
        assertEquals(5, offers.count { it.kind == RewardOffer.Kind.GameReward })
    }

    @Test
    fun theRewardSourceReadsTheClockOnce() = runTest {
        val readAt = Instant.ofEpochSecond(DemoAccount.READ_AT_SECONDS)
        val catalog = DemoRewards.Source { readAt }.rewardCatalog()
        assertEquals(readAt, catalog.fetchedAt)
        assertEquals(DemoRewards.offers, catalog.offers)
    }

    @Test
    fun theSnapshotIsReadAtTheDemosFixedTime() {
        val snapshot = DemoAccount.snapshot()
        assertEquals(Instant.ofEpochSecond(DemoAccount.READ_AT_SECONDS), snapshot.fetchedAt)
        assertNull(snapshot.card)
    }
}
