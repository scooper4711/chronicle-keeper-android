package io.github.scooper4711.chroniclekeeper.record.rules

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReputationLadderTest {
    private val pathfinder = CampaignRules(Campaign.Pathfinder2).reputationLadder
    private val starfinder = CampaignRules(Campaign.Starfinder1).reputationLadder

    @Test
    fun pathfinderStatus() {
        val cases = listOf(
            0 to "Ignored", 19 to "Ignored", 20 to "Liked", 59 to "Liked",
            60 to "Admired", 119 to "Admired", 120 to "Revered", 400 to "Revered",
        )
        for ((reputation, status) in cases) {
            assertEquals(status, pathfinder.status(reputation), "$reputation")
        }
    }

    @Test
    fun starfinderTier() {
        val cases = listOf(
            0 to "Tier 0", 4 to "Tier 0", 5 to "Tier 1", 14 to "Tier 1", 15 to "Tier 2",
            24 to "Tier 2", 25 to "Tier 3", 44 to "Tier 3", 45 to "Tier 4", 90 to "Tier 4",
        )
        for ((reputation, tier) in cases) {
            assertEquals(tier, starfinder.status(reputation), "$reputation")
        }
    }

    @Test
    fun distanceToNextStatus() {
        assertEquals("12 more to Liked", pathfinder.distanceToNextStatus(8))
        assertEquals("52 more to Revered", pathfinder.distanceToNextStatus(68))
        assertEquals("1 more to Tier 2", starfinder.distanceToNextStatus(14))
    }

    @Test
    fun topHasNoNextStatus() {
        assertNull(pathfinder.nextStep(120))
        assertTrue(pathfinder.distanceToNextStatus(120).isEmpty())
        assertTrue(starfinder.distanceToNextStatus(45).isEmpty())
    }

    @Test
    fun thresholdOfStatus() {
        assertEquals(20, pathfinder.threshold("Liked"))
        assertEquals(60, pathfinder.threshold("admired"))
        assertEquals(120, pathfinder.threshold("Revered"))
        assertNull(pathfinder.threshold("Tier 1"))
        assertEquals(5, starfinder.threshold("Tier 1"))
    }

    @Test
    fun campaignsWithoutStatuses() {
        val campaigns = listOf(Campaign.Pathfinder1, Campaign.Starfinder2, Campaign.Other("PFS Playtest"))
        for (campaign in campaigns) {
            val ladder = CampaignRules(campaign).reputationLadder
            assertTrue(ladder.isEmpty)
            assertTrue(ladder.status(30).isEmpty())
            assertTrue(ladder.distanceToNextStatus(30).isEmpty())
            assertNull(ladder.threshold("Liked"))
        }
    }

    @Test
    fun negativeReputation() {
        assertTrue(pathfinder.status(-1).isEmpty())
        assertEquals("1 more to Ignored", pathfinder.distanceToNextStatus(-1))
    }

    @Test
    fun stepsAreSorted() {
        val ladder = ReputationLadder(
            listOf(ReputationLadder.Step("High", 10), ReputationLadder.Step("Low", 0)),
        )
        assertEquals(listOf("Low", "High"), ladder.steps.map { it.name })
        assertEquals("Low", ladder.status(3))
    }
}
