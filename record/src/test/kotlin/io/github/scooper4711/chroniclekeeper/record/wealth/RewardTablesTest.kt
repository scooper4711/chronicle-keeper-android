package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RewardTablesTest {
    private val pathfinder = CampaignRules(Campaign.Pathfinder2)
    private val starfinder = CampaignRules(Campaign.Starfinder2)

    @Test
    fun onlySecondEditionSocietyCampaignsHaveALedger() {
        assertTrue(pathfinder.hasLedger && starfinder.hasLedger)
        assertTrue(!CampaignRules(Campaign.Pathfinder1).hasLedger)
        assertTrue(!CampaignRules(Campaign.Starfinder1).hasLedger)
        assertTrue(!CampaignRules(Campaign.Other("X")).hasLedger)
        assertTrue(pathfinder.currency == Currency.Gold && starfinder.currency == Currency.Credits)
    }

    @Test
    fun pathfinderStartingGold() {
        val cases = listOf(1 to 1_500L, 3 to 7_500L, 5 to 27_000L, 7 to 72_000L, 2 to 1_500L)
        for ((level, copper) in cases) {
            assertEquals(copper, pathfinder.startingFunds(level), "level $level")
        }
    }

    @Test
    fun starfinderStartingCredits() {
        val cases = listOf(1 to 1_500L, 3 to 7_500L, 5 to 27_000L, 7 to 72_000L)
        for ((level, copper) in cases) {
            assertEquals(copper, starfinder.startingFunds(level), "level $level")
        }
    }

    /** Lorespire's Treasure Bundles table, "10 TB" column, in gold pieces. */
    @Test
    fun theHintIsTenTreasureBundles() {
        val gold = listOf(
            14.0, 22.0, 38.0, 64.0, 100.0, 150.0, 220.0, 300.0, 440.0, 600.0, 860.0, 1_240.0, 1_880.0, 2_740.0,
            4_080.0, 6_200.0, 9_600.0, 15_600.0, 26_600.0, 36_800.0,
        )
        for ((index, amount) in gold.withIndex()) {
            assertEquals((amount * 100).toLong(), pathfinder.fundsHint(index + 1), "level ${index + 1}")
        }
        assertNull(pathfinder.fundsHint(21))
    }

    @Test
    fun theStarfinderHintIsTheCreditsAwarded() {
        assertEquals(1_400L, starfinder.fundsHint(1))
        assertEquals(60_000L, starfinder.fundsHint(10))
        assertNull(starfinder.fundsHint(11))
        assertNull(CampaignRules(Campaign.Pathfinder1).fundsHint(1))
    }
}
