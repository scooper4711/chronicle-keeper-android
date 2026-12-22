package io.github.scooper4711.chroniclekeeper.record.models

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureTitle
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.storage.SecondInstantSerializer
import java.time.Instant
import kotlinx.serialization.Serializable

/** An adventure as a session row links to it. */
@Serializable
data class AdventureReference(
    /** Paizo's product ID from the product link ("btq0e8yu"), or empty when the row has no link. */
    val productID: String,
    val title: String,
    /** The product link's description, which says what kind of adventure it is and its levels. */
    val summary: String
) {
    /**
     * The title with the levels it is for after it, "#6-04: Sample Scenario (3–7)", or the plain title when its
     * levels aren't known.
     */
    val titleWithLevels: String
        get() {
            val range = AdventureClassifier.levelRange(this) ?: return shownTitle
            return "$shownTitle (${range.shortText})"
        }

    /** The title as the app shows it (`AdventureTitle.shown`). */
    val shownTitle: String
        get() = AdventureTitle.shown(title)
}

/** The Points column: Achievement Points and GM credit. */
@Serializable
data class SessionPoints(
    val achievementPoints: Double,
    val gmCredits: Double,
    /** The campaign the Achievement Points are for ("Achievement Points - PFS(2ed)"). */
    val campaign: Campaign
)

/** One row of the Sessions tab: a session that applied to one of the player's characters. */
@Serializable
data class PlayedSession(
    /**
     * As paizo.com gives it, which for some convention sessions is not at all: `EventDates` works out when such a
     * session counts as played, and `SessionProgress.date` carries it.
     */
    @Serializable(with = SecondInstantSerializer::class)
    val date: Instant?,
    val gameMaster: String,
    val adventure: AdventureReference,
    val points: SessionPoints,
    val eventCode: String,
    val eventName: String,
    val sessionNumber: Int,
    /** "123456-2001" on a played session; only "123456" when the player was the GM. */
    val playerNumber: String,
    val characterName: String,
    /** The faction the session's reputation went to, or empty when the site shows "—". */
    val faction: String,
    /** The reputation earned, or null when the site shows "—". */
    val reputation: Double?,
    /** True when the player ran this session and applied the credit to the character. */
    val isGameMaster: Boolean,
    val notes: String,
    /**
     * Set for a session paizo.com doesn't list yet, which the app made from a chronicle sheet the user added
     * (R1.14); null for every session from paizo.com.
     */
    val unreportedID: String?
) {
    constructor(fields: PlayedSessionFields) : this(
        date = fields.date,
        gameMaster = fields.gameMaster,
        adventure = fields.adventure,
        points = fields.points,
        eventCode = fields.eventCode,
        eventName = fields.eventName,
        sessionNumber = fields.sessionNumber,
        playerNumber = fields.playerNumber,
        characterName = fields.characterName,
        faction = fields.faction,
        reputation = fields.reputation,
        isGameMaster = fields.isGameMaster,
        notes = fields.notes,
        unreportedID = fields.unreportedID
    )

    val id: String
        get() = unreportedKey ?: "$eventCode#$sessionNumber#$characterName"

    /**
     * Names the session among its own character's sessions, without the character's name: the player can rename
     * a character on paizo.com, so anything the user keeps for a session (a chronicle sheet, a correction) is
     * filed under this and the character number.
     */
    val keyWithinCharacter: String
        get() = unreportedKey ?: "$eventCode#$sessionNumber"

    /**
     * The key this session had in 0.1.2 and earlier, when a number paizo.com writes with commas ("1,234,567") read
     * as 0 (Apple #116); null for a number below 1,000, which has no comma.
     */
    val keyReadAsZero: String?
        get() = if (isReported && sessionNumber >= 1_000) "$eventCode#0" else null

    private val unreportedKey: String?
        get() = unreportedID?.let(UnreportedSheet::key)

    /** Whether paizo.com lists the session. */
    val isReported: Boolean
        get() = unreportedID == null

    /** The character number when the row names one (played sessions only). */
    val characterNumber: String?
        get() = if ("-" in playerNumber) playerNumber else null

    val campaign: Campaign
        get() = points.campaign
}

/** The values a `PlayedSession` is made from, so that it can be built field by field. */
data class PlayedSessionFields(
    val date: Instant? = null,
    val gameMaster: String = "",
    val adventure: AdventureReference = AdventureReference(productID = "", title = "", summary = ""),
    val points: SessionPoints = SessionPoints(achievementPoints = 0.0, gmCredits = 0.0, campaign = Campaign.Other("")),
    val eventCode: String = "",
    val eventName: String = "",
    val sessionNumber: Int = 0,
    val playerNumber: String = "",
    val characterName: String = "",
    val faction: String = "",
    val reputation: Double? = null,
    val isGameMaster: Boolean = false,
    val notes: String = "",
    val unreportedID: String? = null
)
