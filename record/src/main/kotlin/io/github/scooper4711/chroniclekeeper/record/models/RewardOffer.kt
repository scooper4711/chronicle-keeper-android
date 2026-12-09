package io.github.scooper4711.chroniclekeeper.record.models

import io.github.scooper4711.chroniclekeeper.record.storage.SecondInstantSerializer
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A free reward the Boons tab offers every player of a campaign: a row of one of its "Rewards purchaseable with …"
 * lists. Whether a character may claim it is `RewardEligibility`'s to say.
 */
@Serializable
data class RewardOffer(
    val kind: Kind,
    val campaign: Campaign,
    /** As the list names it, which is also how "Boons you have purchased" names it once claimed. */
    val name: String,
    /** The list's description, which ends with the condition where there is one. */
    val summary: String
) {
    @Serializable
    enum class Kind {
        /** Free once the character has played the adventure. */
        @SerialName("chronicleBoon") ChronicleBoon,

        /** Free once the character meets a condition, such as a reputation. */
        @SerialName("gameReward") GameReward;

        /** The name the case has in a reward's identity: its saved text. */
        val rawValue: String
            get() = when (this) {
                ChronicleBoon -> "chronicleBoon"
                GameReward -> "gameReward"
            }
    }

    constructor(type: RewardPointType, name: String, summary: String) : this(type.kind, type.campaign, name, summary)

    val id: String
        get() = "${campaign.shortName}|${kind.rawValue}|$name"
}

/**
 * What a list's rewards cost, as the Boons tab words it: "Chronicle Boons - PFS(2ed)" or "Game Rewards - SFS".
 * Every reward of these two kinds costs nothing; the other point types (Achievement Points, Playtest Points) are
 * spent, and the app leaves their lists alone.
 */
data class RewardPointType(val kind: RewardOffer.Kind, val campaign: Campaign) {
    companion object {
        private val kinds = mapOf(
            "Chronicle Boons" to RewardOffer.Kind.ChronicleBoon,
            "Game Rewards" to RewardOffer.Kind.GameReward
        )

        /** Null for a point type whose rewards aren't free, and for a campaign the app doesn't know. */
        fun parse(text: String): RewardPointType? {
            val parts = text.split(" - ", limit = 2).map { it.trim() }
            if (parts.size != 2) return null
            val kind = kinds[parts[0]] ?: return null
            val campaign = Campaign(parts[1])
            return if (campaign is Campaign.Other) null else RewardPointType(kind, campaign)
        }
    }
}

/**
 * The free reward lists, and when they were read. They are the same for every player, so the saved copy is read
 * again only when it has grown old.
 */
@Serializable
data class RewardCatalog(
    val offers: List<RewardOffer>,
    @Serializable(with = SecondInstantSerializer::class)
    val fetchedAt: Instant
) {
    /**
     * Whether the lists should be read again: after 30 days, or after a day when the last reading found none, which
     * is either an account without these campaigns or a page the app no longer understands.
     */
    fun isStale(now: Instant): Boolean {
        val limit = if (offers.isEmpty()) DAY else DAY.multipliedBy(30)
        return Duration.between(fetchedAt, now) > limit
    }
}

private val DAY: Duration = Duration.ofDays(1)

/** Where the reward lists come from: paizo.com, or the demo account. */
interface RewardCatalogSource {
    suspend fun rewardCatalog(): RewardCatalog
}
