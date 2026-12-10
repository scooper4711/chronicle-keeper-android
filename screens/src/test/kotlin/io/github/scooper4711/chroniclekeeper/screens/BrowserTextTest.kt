package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterLevel
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import kotlin.test.Test
import kotlin.test.assertEquals

/** The texts the browser composes, and the rewards' words. */
class BrowserTextTest {
    @Test
    fun initialsAreTheFirstLettersOfTheFirstTwoWords() {
        val cases = listOf(
            "Sample" to "S",
            "Sample Hero" to "SH",
            "Sample Hero Junior" to "SH",
            "  Sample   Friend " to "SF",
            "" to "?",
            "   " to "?",
            // A letter and its combining accent are one letter, as Swift's `Character` is.
            "E\u0301cho Sample" to "E\u0301S"
        )
        for ((name, initials) in cases) assertEquals(initials, BrowserText.initials(name), "\"$name\"")
    }

    @Test
    fun theLevelLineGivesTheLevelAndTheWayToTheNext() {
        val level = CharacterLevel(level = 3, xp = 28.0, xpIntoLevel = 4.0, xpPerLevel = 12.0)
        assertEquals("Lv 3 \u00B7 4/12 XP", BrowserText.levelLine(level))
    }

    @Test
    fun theNotMatchedLinesSayWhatMatchedNoCharacter() {
        assertEquals(
            "3 sessions belong to no character on your Summary tab", BrowserText.unmatchedSessions(3)
        )
        val boon = Boon("Sample Friend", "Sample Charm", "", 1, false, null, "https://example.com/boon")
        assertEquals(
            "Boon Sample Charm for Sample Friend: no single character has that name", BrowserText.unmatchedBoon(boon)
        )
    }

    @Test
    fun oneRewardIsNamedWithItsKind() {
        assertEquals(
            "There's a Game Reward you're eligible for: Sample Mentor",
            ClaimText.summary(listOf(reward(RewardOffer.Kind.GameReward, "Sample Mentor")))
        )
        assertEquals(
            "There's a Chronicle Boon you're eligible for: Sample Charm",
            ClaimText.summary(listOf(reward(RewardOffer.Kind.ChronicleBoon, "Sample Charm")))
        )
    }

    @Test
    fun severalRewardsAreCounted() {
        val rewards = listOf(
            reward(RewardOffer.Kind.GameReward, "Sample Mentor"), reward(RewardOffer.Kind.ChronicleBoon, "Sample Charm")
        )
        assertEquals("There are 2 free rewards you're eligible for", ClaimText.summary(rewards))
    }

    @Test
    fun aRewardWithoutOffersIsAChronicleBoon() {
        assertEquals("Chronicle Boon", ClaimText.kind(ClaimableReward(emptyList(), "", emptyList(), "")))
    }

    private fun reward(kind: RewardOffer.Kind, name: String) = ClaimableReward(
        offers = listOf(RewardOffer(kind, Campaign.Pathfinder2, name, "")),
        reason = "",
        sessionIDs = emptyList(),
        faction = ""
    )
}
