package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.adventures.LevelTable
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterLevel
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import java.util.Locale

/** A character with its sessions, XP and level. */
data class CharacterRecord(
    val summary: CharacterSummary,
    /** Newest first. */
    val sessions: List<SessionProgress>,
    val level: CharacterLevel,
    val settings: CharacterSettings
) {
    val id: String
        get() = summary.number

    val campaign: Campaign
        get() = summary.campaign

    val name: String
        get() = summary.name

    /**
     * How many of the sessions paizo.com doesn't list yet (R1.14): the level and the ledger count them, and say
     * so.
     */
    val unreportedCount: Int
        get() = sessions.count { !it.isReported }
}

/**
 * Every character with the sessions that belong to it, and the sessions no character could be found for. Immutable:
 * `attaching` returns a roster with the boons given to their characters.
 */
class CharacterRoster private constructor(
    val characters: List<CharacterRecord>,
    val unmatchedSessions: List<PlayedSession>,
    /** When each session counts as played, worked out from the whole account's sessions. */
    val eventDates: EventDates,
    /** Each character's boons, by character number. */
    val boonsByCharacter: Map<String, List<Boon>>,
    /** Boons whose character name matches no character, or more than one. */
    val unmatchedBoons: List<Boon>
) {
    constructor(
        summaries: List<CharacterSummary>,
        sessions: List<PlayedSession>,
        settings: Map<String, CharacterSettings> = emptyMap(),
        /** The levels of the adventures paizo.com gives none for. */
        table: LevelTable = LevelTable.bundled
    ) : this(RosterBuilder(table).build(summaries, sessions, settings))

    private constructor(built: RosterBuilder.Built) :
        this(built.characters, built.unmatchedSessions, built.eventDates, emptyMap(), emptyList())

    /**
     * This roster with each boon given to the character it names. The Boons tab shows only names, so a name two
     * characters share leaves the boon unmatched rather than guessing.
     */
    fun attaching(boons: List<Boon>): CharacterRoster {
        val byName = characters.groupBy { it.name.lowercase(Locale.ROOT) }
        val attached = mutableMapOf<String, MutableList<Boon>>()
        val unmatched = mutableListOf<Boon>()
        for (boon in boons) {
            val matches = byName[boon.characterName.lowercase(Locale.ROOT)]
            if (matches != null && matches.size == 1) {
                attached.getOrPut(matches[0].id) { mutableListOf() }.add(boon)
            } else {
                unmatched.add(boon)
            }
        }
        return CharacterRoster(characters, unmatchedSessions, eventDates, attached, unmatched)
    }

    fun boons(number: String): List<Boon> = boonsByCharacter[number] ?: emptyList()

    fun characters(campaign: Campaign): List<CharacterRecord> = characters.filter { it.campaign == campaign }

    /** The campaigns that have characters, in sidebar order. */
    val campaigns: List<Campaign>
        get() = characters.map { it.campaign }.distinct().sortedBy { it.sortOrder }
}

/** Works out a roster's characters; the Swift does it in the initializer. */
private class RosterBuilder(private val table: LevelTable) {
    class Built(
        val characters: List<CharacterRecord>,
        val unmatchedSessions: List<PlayedSession>,
        val eventDates: EventDates
    )

    fun build(
        summaries: List<CharacterSummary>,
        sessions: List<PlayedSession>,
        settings: Map<String, CharacterSettings>
    ): Built {
        val matcher = CharacterMatcher(summaries)
        val byNumber = mutableMapOf<String, MutableList<PlayedSession>>()
        val unmatched = mutableListOf<PlayedSession>()
        for (session in sessions) {
            val number = matcher.characterNumber(session)
            if (number != null) byNumber.getOrPut(number) { mutableListOf() }.add(session) else unmatched.add(session)
        }
        // From every session, as another character's session can be the one that dates an event.
        val eventDates = EventDates(sessions)
        val unreported = UnreportedSessions(sessions)
        val characters = summaries.map { summary ->
            val calculator = ProgressCalculator(summary.campaign, eventDates, table)
            val own = settings[summary.number] ?: CharacterSettings()
            // The sheets added ahead of their report count as sessions (R1.14), newer than the rest of their day.
            val played = unreported.sessions(summary, own) + (byNumber[summary.number] ?: emptyList())
            record(summary, calculator.history(played, own), own)
        }
        return Built(characters, unmatched, eventDates)
    }

    private fun record(
        summary: CharacterSummary,
        progress: List<SessionProgress>,
        settings: CharacterSettings
    ): CharacterRecord {
        val calculator = ProgressCalculator(summary.campaign)
        // Lost XP (the Guide's "Applying Credit" level cap) never counts toward the total.
        val xp = progress.fold(0.0) { total, session -> total + session.xp - session.xpLost }
        val level = calculator.level(xp, settings.startingLevel)
        return CharacterRecord(summary, progress, level, settings)
    }
}
