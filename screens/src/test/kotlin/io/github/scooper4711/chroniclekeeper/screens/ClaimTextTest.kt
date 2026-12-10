package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The fixed words of the claim sparkle's list, which rewards each place shows, and how the sparkle moves. */
class ClaimTextTest {
    private fun offer(name: String, summary: String = "Does something made up.") =
        RewardOffer(RewardOffer.Kind.ChronicleBoon, Campaign.Pathfinder2, name, summary)

    private fun reward(
        name: String,
        sessions: List<String> = emptyList(),
        faction: String = ""
    ) = ClaimableReward(listOf(offer(name)), "You played a made-up one", sessions, faction)

    private val boonA = offer("Sample Scenario Boon A", "First made-up boon.")
    private val boonB = offer("Sample Scenario Boon B", "Second made-up boon.")

    @Test
    fun theFixedNotesAreTheSwiftsWords() {
        assertEquals(
            "Your Chronicle Sheet says which one you earned: claiming one rules out the other.", ClaimText.CHOICE_NOTE
        )
        assertEquals(
            "They're free. On paizo.com, choose the character, open the list and press Purchase, then refresh here.",
            ClaimText.HOW_TO_CLAIM
        )
        assertEquals("Claim on paizo.com", ClaimText.CLAIM_BUTTON)
        assertEquals("Opens the Boons tab of My Organized Play in your browser", ClaimText.CLAIM_HELP)
        assertEquals("Shows what to claim on paizo.com", ClaimText.SPARKLE_HINT)
        assertEquals("Ready to Claim", ClaimText.READY_TO_CLAIM)
    }

    @Test
    fun theTitleOverTheListCountsTheRewards() {
        assertEquals("Ready to Claim (2)", ClaimText.readyTitle(listOf(reward("One"), reward("Two"))))
    }

    @Test
    fun aFactionsTileShowsOnlyTheRewardsItsReputationEarned() {
        val rewards = listOf(
            reward("One", faction = "Sample Faction"), reward("Two"), reward("Three", faction = "Other")
        )
        assertEquals(listOf("One"), ClaimText.forFaction(rewards, "Sample Faction").map { it.title })
        assertEquals(emptyList(), ClaimText.forFaction(rewards, "Nobody"))
        // A reward earned another way has no faction, and no tile asks for the empty name.
        assertEquals(listOf("Two"), ClaimText.forFaction(rewards, "").map { it.title })
    }

    @Test
    fun aSessionShowsTheRewardsItEarned() {
        val rewards = listOf(
            reward("One", sessions = listOf("a", "b")), reward("Two", sessions = listOf("b")), reward("Three")
        )
        assertEquals(listOf("One"), ClaimText.forSession(rewards, "a").map { it.title })
        assertEquals(listOf("One", "Two"), ClaimText.forSession(rewards, "b").map { it.title })
        assertEquals(emptyList(), ClaimText.forSession(rewards, "c"))
    }

    @Test
    fun aSingleRewardsRowHasItsDescriptionAndNoChoiceNote() {
        val row = ClaimableRewardRowState.of(reward("Sample Charm"))
        assertEquals("Sample Charm", row.title)
        assertEquals(listOf("Does something made up."), row.descriptions)
        assertNull(row.choiceNote)
        assertEquals("You played a made-up one", row.reason)
    }

    @Test
    fun aChoiceRowPutsEachBoonsLetterFirstAndSaysOnlyOneWasEarned() {
        val row = ClaimableRewardRowState.of(ClaimableReward(listOf(boonA, boonB), "You played it", emptyList(), ""))
        assertEquals("Sample Scenario: Boon A or Boon B", row.title)
        assertEquals(listOf("A: First made-up boon.", "B: Second made-up boon."), row.descriptions)
        assertEquals(ClaimText.CHOICE_NOTE, row.choiceNote)
    }

    @Test
    fun aChoiceOfferWithoutAWordInItsNameKeepsItsDescription() {
        val nameless = offer("", "Nameless boon.")
        val row = ClaimableRewardRowState.of(ClaimableReward(listOf(nameless, boonB), "", emptyList(), ""))
        assertEquals("Nameless boon.", row.descriptions.first())
    }

    @Test
    fun theSparkleIsStillWhereAskedAndWhereTheDeviceRemovesAnimations() {
        assertTrue(SparkleMotion.reducesMotion(0f))
        assertFalse(SparkleMotion.reducesMotion(1f))
        assertFalse(SparkleMotion.reducesMotion(0.5f))
        assertTrue(SparkleMotion.isStill(isStill = true, animatorDurationScale = 1f))
        assertTrue(SparkleMotion.isStill(isStill = false, animatorDurationScale = 0f))
        assertFalse(SparkleMotion.isStill(isStill = false, animatorDurationScale = 1f))
    }

    @Test
    fun theSparkleBreathesOnceInFiveSecondsAndFadesToFortyPercent() {
        assertEquals(5_000, SparkleMotion.BREATH_MILLIS)
        assertEquals(0.4f, SparkleMotion.FAINTEST)
    }
}
