package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import kotlin.test.Test
import kotlin.test.assertEquals

/** The port's own tests of the requirement parser and of a reward's name: what the Swift tests leave to the lists. */
class RewardRequirementOwnTest {
    private fun offer(name: String, summary: String, type: String = "Game Rewards - PFS(2ed)"): RewardOffer =
        RewardOffer(checkNotNull(RewardPointType.parse(type)), name, summary)

    @Test
    fun anyFactionIsAnEmptyFactionWhateverItsCase() {
        val requirement = RewardRequirementParser.requirement(
            offer("Sample Reward", "Character must be Revered by ANY faction to obtain.")
        )
        assertEquals(RewardRequirement.Reputation(120, ""), requirement)
    }

    @Test
    fun aReputationNumberInAnotherScriptIsNoNumber() {
        val requirement = RewardRequirementParser.requirement(
            offer("Sample Reward", "Must have \u0663 Reputation with Sample Faction to obtain.")
        )
        assertEquals(RewardRequirement.Unknown, requirement)
    }

    @Test
    fun aSessionCountInAnotherScriptIsNoCount() {
        val requirement = RewardRequirementParser.requirement(
            offer("Sample Reward", "Must have played \u0663 sessions to obtain.")
        )
        // As in the Swift, the reading falls through to the adventures-played wording.
        val expected = RewardAdventure(titles = listOf("\u0663 sessions"))
        assertEquals(RewardRequirement.Played(listOf(expected), false), requirement)
    }

    @Test
    fun allOfAWordIsNotEveryPart() {
        val requirement = RewardRequirementParser.requirement(
            offer("Sample Reward", "Must have played allegiance training to obtain.")
        )
        val expected = RewardAdventure(titles = listOf("allegiance training"))
        assertEquals(RewardRequirement.Played(listOf(expected), false), requirement)
    }

    @Test
    fun aQuotedTitleStandsAlone() {
        val requirement = RewardRequirementParser.requirement(
            offer("Sample Reward", "Must have played \"Sample Title\" from the Sample Guide to obtain.")
        )
        val expected = RewardAdventure(titles = listOf("Sample Title"))
        assertEquals(RewardRequirement.Played(listOf(expected), false), requirement)
    }

    @Test
    fun aBountyInTheNameGivesItsCode() {
        val requirement = RewardRequirementParser.requirement(
            offer("Pathfinder Bounty #19: Sample Bounty", "", "Chronicle Boons - PFS(2ed)")
        )
        assertEquals(listOf("Bounty 19"), requirement.adventures.map { it.code })
    }

    @Test
    fun aStatusThatTheCampaignsLadderLacksIsUnknown() {
        val requirement = RewardRequirementParser.requirement(
            offer("Sample Reward", "Must be Liked by Sample Lodge to obtain.", "Game Rewards - SFS")
        )
        assertEquals(RewardRequirement.Unknown, requirement)
    }

    @Test
    fun aNameWithoutALetterHasNoLetter() {
        assertEquals("", RewardName.letter("Sample Reward"))
        assertEquals("Boon C", RewardName.letter("Sample Scenario #1\u201301: Sample Boon C"))
        assertEquals("sample reward", RewardName.key("  Sample\u00A0Reward "))
    }
}
