package io.github.scooper4711.chroniclekeeper.record.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The advancement speed a character used for a session. */
@Serializable
enum class Track {
    @SerialName("normal") Normal,
    @SerialName("slow") Slow;

    /** The share of the normal rewards this track earns. */
    val rewardFactor: Double
        get() = if (this == Slow) 0.5 else 1.0

    val displayName: String
        get() = if (this == Slow) "Slow" else "Normal"
}

/** Where a session's track came from, so the app can say why. */
@Serializable
enum class TrackSource {
    /** The user chose it for this session. */
    @SerialName("override") Override,

    /** The session's chronicle sheet gives the slow track's half XP, or the full amount (R2.11). */
    @SerialName("chronicle") Chronicle,

    /** Worked out from the reputation the session earned. */
    @SerialName("inferred") Inferred,

    /** The campaign didn't allow slow track yet. */
    @SerialName("campaignRule") CampaignRule,

    /** Nothing told us, so the character's default applies. */
    @SerialName("characterDefault") CharacterDefault
}
