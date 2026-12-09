package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading

/**
 * A chronicle sheet the user added before paizo.com lists its session (R1.14). What was read from it is kept with
 * the other readings, under a key of its own, and the app shows it as a session until the report arrives.
 */
object UnreportedSheet {
    internal const val KEY_PREFIX = "unreported/"

    /** The key an unreported sheet's reading, gold, correction and purchases are filed under. */
    fun key(id: String): String = KEY_PREFIX + id

    /** The sheet's ID when the key is an unreported sheet's. */
    fun idOfKey(key: String): String? = if (key.startsWith(KEY_PREFIX)) key.removePrefix(KEY_PREFIX) else null

    /**
     * The session a sheet stands for until paizo.com has it: the adventure from the sheet's number, played by this
     * character on the sheet's day. Everything only paizo.com knows (Game Master, reputation, points) is empty.
     */
    fun session(
        id: String,
        reading: SheetReading,
        character: CharacterSummary,
        adventure: AdventureReference? = null
    ): PlayedSession = PlayedSession(
        PlayedSessionFields(
            date = reading.playedOn?.let(SheetDay::date) ?: reading.addedAt,
            adventure = adventure ?: ownAdventure(reading),
            points = SessionPoints(achievementPoints = 0.0, gmCredits = 0.0, campaign = character.campaign),
            eventCode = reading.eventCode ?: "",
            playerNumber = character.number,
            characterName = character.name,
            unreportedID = id
        )
    )

    /** The adventure as the reading alone gives it: the name and levels a catalog gave, or only the number. */
    private fun ownAdventure(reading: SheetReading): AdventureReference {
        val title = reading.title ?: reading.code?.let(AdventureClassifier::titleForCode) ?: "Chronicle Sheet"
        return AdventureReference(productID = "", title = title, summary = reading.levels?.summaryText ?: "")
    }
}
