package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The port's own tests of what the claimant and a reward's identity decide where the Swift tests leave it open. */
class RewardEligibilityOwnTest {
    @Test
    fun aClaimWithoutOffersHasNoIdOrTitle() {
        val claim = ClaimableReward(emptyList(), "", emptyList(), "")
        assertEquals("", claim.id)
        assertEquals("", claim.title)
    }

    @Test
    fun aSingleRewardsTitleIsItsName() {
        val offer = RewardConditions.offer("Wayfinder")
        val claim = ClaimableReward(listOf(offer), "reason", emptyList(), "")
        assertEquals("Wayfinder", claim.title)
        assertEquals(offer.id, claim.id)
    }

    @Test
    fun theFactionAtTheTopOfEqualsIsTheFirst() {
        val factions = listOf(NamedValue("Sample Lodge", 30), NamedValue("Sample Guild", 30))
        val record = RewardFactory.record(factions = factions)
        val earning = Claimant(record).earning(RewardRequirement.Reputation(20, ""))
        assertEquals("Sample Lodge", earning?.faction)
    }

    @Test
    fun noFactionAtAllEarnsNothing() {
        val earning = Claimant(RewardFactory.record()).earning(RewardRequirement.Reputation(20, ""))
        assertNull(earning)
    }

    @Test
    fun aSessionCountOfZeroEarnsNothing() {
        val record = RewardFactory.record(playing = listOf("#9-01: Sample Scenario 1"))
        assertNull(Claimant(record).earning(RewardRequirement.Sessions(0)))
    }

    @Test
    fun anUnknownRequirementEarnsNothing() {
        assertNull(Claimant(RewardFactory.record()).earning(RewardRequirement.Unknown))
    }
}
