package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward

/**
 * The words for rewards that are waiting (the Swift's `ClaimText`, in `ClaimSparkle.swift`). Its two fixed notes,
 * `choiceNote` and `howToClaim`, are shown as they are, so they go to the app module's string resources with the
 * screen that shows them.
 */
object ClaimText {
    /** "There's a Chronicle Boon you're eligible for: …", or how many there are. */
    fun summary(rewards: List<ClaimableReward>): String {
        val reward = rewards.singleOrNull()
            ?: return "There are ${rewards.size} free rewards you're eligible for"
        return "There's a ${kind(reward)} you're eligible for: ${reward.title}"
    }

    fun kind(reward: ClaimableReward): String =
        if (reward.offers.firstOrNull()?.kind == RewardOffer.Kind.GameReward) "Game Reward" else "Chronicle Boon"
}
