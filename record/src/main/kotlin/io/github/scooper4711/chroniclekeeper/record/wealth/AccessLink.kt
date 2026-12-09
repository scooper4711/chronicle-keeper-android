package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/**
 * What the user says makes a marked purchase Society legal (R5.10): a boon or a Chronicle Sheet, of the buyer or of
 * another character in the same campaign. The app doesn't check that it grants the item: the user vouches for it.
 * The names are copied in, so the purchase reads the same offline and after paizo.com stops listing the source.
 */
@Serializable
data class AccessLink(
    val kind: Kind,
    /** `Boon.id` for a boon; `chronicleID(characterNumber, sessionKey)` for a Chronicle Sheet. */
    val sourceID: String,
    /** The boon's name, or the adventure's title. */
    val sourceName: String = "",
    /** The character the boon or the Chronicle Sheet belongs to. */
    val characterName: String = ""
) {
    /**
     * What a purchase is linked to. Not an enum, so that a kind a later version adds is kept as it was read: the
     * link is still shown by the names copied into it and written back unchanged. An enum would fail on it, and
     * one unreadable link would stop the whole character's ledger from loading.
     */
    @JvmInline
    @Serializable
    value class Kind(val rawValue: String) {
        companion object {
            val Boon = Kind("boon")
            val Chronicle = Kind("chronicle")
        }
    }

    constructor(boon: Boon) : this(Kind.Boon, boon.id, boon.name, boon.characterName)

    /** The Chronicle Sheet of one of a character's sessions. */
    constructor(session: PlayedSession, character: CharacterRecord) : this(
        Kind.Chronicle,
        chronicleID(characterNumber = character.id, sessionKey = session.keyWithinCharacter),
        session.adventure.title,
        character.name
    )

    /** Names the source among boons and Chronicle Sheets alike. */
    val key: String
        get() = "${kind.rawValue}:$sourceID"

    /**
     * "A. Player's boon Sample Boon", or "A. Player's Chronicle Sheet for Sample Scenario #1-01". A kind this
     * version doesn't know is named only by what it copied in.
     */
    val sourceDescription: String
        get() = when (kind) {
            Kind.Boon -> "$characterName's boon $sourceName"
            Kind.Chronicle -> "$characterName's Chronicle Sheet for $sourceName"
            else -> "$characterName's $sourceName"
        }

    /** What the purchase's check is called: "Linked to a boon". */
    val linkedLabel: String
        get() = when (kind) {
            Kind.Boon -> "Linked to a boon"
            Kind.Chronicle -> "Linked to a Chronicle Sheet"
            else -> "Linked"
        }

    /** The menu item that takes the link off: "Unlink Boon". */
    val unlinkTitle: String
        get() = when (kind) {
            Kind.Boon -> "Unlink Boon"
            Kind.Chronicle -> "Unlink Chronicle Sheet"
            else -> "Unlink"
        }

    companion object {
        /** Names a session by its character's number, as the character's name can change on paizo.com. */
        fun chronicleID(characterNumber: String, sessionKey: String): String = "$characterNumber/$sessionKey"
    }
}
