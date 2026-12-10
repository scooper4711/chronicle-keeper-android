package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward

/**
 * The words for rewards that are waiting (the Swift's `ClaimText`, in `ClaimSparkle.swift`), and which of a
 * character's rewards each place on the page shows. The fixed notes are here, not in the app module's string
 * resources, so that the tests can read them.
 */
object ClaimText {
    const val CHOICE_NOTE = "Your Chronicle Sheet says which one you earned: claiming one rules out the other."
    const val HOW_TO_CLAIM =
        "They're free. On paizo.com, choose the character, open the list and press Purchase, then refresh here."

    /** The button that opens the Boons tab, and the Swift's help on it, which has no hover here. */
    const val CLAIM_BUTTON = "Claim on paizo.com"
    const val CLAIM_HELP = "Opens the Boons tab of My Organized Play in your browser"

    /** What TalkBack says a tap on the sparkle does (the Swift's accessibility hint). */
    const val SPARKLE_HINT = "Shows what to claim on paizo.com"

    /** The label of a session's fact, and the start of the boons section's line. */
    const val READY_TO_CLAIM = "Ready to Claim"

    /** "There's a Chronicle Boon you're eligible for: …", or how many there are. */
    fun summary(rewards: List<ClaimableReward>): String {
        val reward = rewards.singleOrNull()
            ?: return "There are ${rewards.size} free rewards you're eligible for"
        return "There's a ${kind(reward)} you're eligible for: ${reward.title}"
    }

    fun kind(reward: ClaimableReward): String =
        if (reward.offers.firstOrNull()?.kind == RewardOffer.Kind.GameReward) "Game Reward" else "Chronicle Boon"

    /** "Ready to Claim (2)", the heading over the list in the boons section. */
    fun readyTitle(rewards: List<ClaimableReward>): String = "$READY_TO_CLAIM (${rewards.size})"

    /** What a faction's tile sparkles for: the rewards its reputation earned (`ReputationGrid`). */
    fun forFaction(rewards: List<ClaimableReward>, faction: String): List<ClaimableReward> =
        rewards.filter { it.faction == faction }

    /** The rewards a session earned that the character hasn't claimed (`AdventureCells.claimable`, R3.9). */
    fun forSession(rewards: List<ClaimableReward>, sessionId: String): List<ClaimableReward> =
        rewards.filter { sessionId in it.sessionIDs }
}

/** One reward in the list (`ClaimableRewardRow`): its title, what each offer does, and why it is free now. */
data class ClaimableRewardRowState(
    val title: String,
    /** What each offer does; a lettered boon's has its letter first ("A: ..."). */
    val descriptions: List<String>,
    /** Said when the rewards are alternatives, of which the Chronicle Sheet says which was earned; else null. */
    val choiceNote: String?,
    val reason: String
) {
    companion object {
        fun of(reward: ClaimableReward) = ClaimableRewardRowState(
            title = reward.title,
            descriptions = reward.offers.map { description(reward, it) },
            choiceNote = if (reward.isChoice) ClaimText.CHOICE_NOTE else null,
            reason = reward.reason
        )

        /** What the reward does; a lettered boon's has its letter first. */
        private fun description(reward: ClaimableReward, offer: RewardOffer): String {
            val letter = offer.name.split(' ').lastOrNull { it.isNotEmpty() }
            return if (reward.isChoice && letter != null) "$letter: ${offer.summary}" else offer.summary
        }
    }
}

/** How the sparkle moves (`SparkleSymbol`): it breathes, unless it is held still or the device reduces motion. */
object SparkleMotion {
    /** One breath out and in: twelve a minute, a sleeper's pace. */
    const val BREATH_MILLIS = 5_000

    /** How far it fades at the end of a breath out; it stays easy to see. */
    const val FAINTEST = 0.4f

    /**
     * Whether the device reduces motion: Android has no one switch, but "Remove animations" sets the animator
     * duration scale to 0, which is what every well-behaved animation reads.
     */
    fun reducesMotion(animatorDurationScale: Float): Boolean = animatorDurationScale == 0f

    /** `isStill` holds it still where many show at once, as in the sidebar. */
    fun isStill(isStill: Boolean, animatorDurationScale: Float): Boolean =
        isStill || reducesMotion(animatorDurationScale)
}
