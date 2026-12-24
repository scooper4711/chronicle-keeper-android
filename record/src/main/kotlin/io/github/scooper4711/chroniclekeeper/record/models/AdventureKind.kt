package io.github.scooper4711.chroniclekeeper.record.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What sort of adventure a session was, which decides its normal XP. */
@Serializable
enum class AdventureKind {
    @SerialName("scenario") Scenario,
    @SerialName("questSeries1") QuestSeries1,
    @SerialName("questSeries2") QuestSeries2,
    @SerialName("bounty") Bounty,
    @SerialName("adventure") Adventure,
    @SerialName("other") Other;

    val displayName: String
        get() = when (this) {
            Scenario -> "Scenario"
            QuestSeries1, QuestSeries2 -> "Quest"
            Bounty -> "Bounty"
            Adventure -> "Adventure"
            Other -> "Other"
        }

    /** Bounties can be replayed for credit; other adventures normally cannot. */
    val isRepeatable: Boolean
        get() = this == Bounty
}
