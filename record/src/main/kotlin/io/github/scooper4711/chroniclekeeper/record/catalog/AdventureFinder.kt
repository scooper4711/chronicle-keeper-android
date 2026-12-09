package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate

/** Whether a character can play an adventure, and if not, why. */
sealed interface Eligibility {
    data object Eligible : Eligibility

    data class AlreadyPlayed(val date: SessionDate) : Eligibility

    data class OutsideLevels(val level: Int, val range: LevelRange) : Eligibility

    val isEligible: Boolean
        get() = this == Eligible
}

data class Candidate(val character: CharacterRecord, val eligibility: Eligibility) {
    val id: String
        get() = character.id
}

/** "Who can play X?": the characters in the adventure's campaign, those who can play it first. */
object AdventureFinder {
    fun candidates(adventure: AdventureEntry, roster: CharacterRoster): List<Candidate> =
        roster.characters(adventure.campaign)
            .map { Candidate(it, eligibility(it, adventure)) }
            .sortedWith(::compareCandidates)

    fun eligibility(character: CharacterRecord, adventure: AdventureEntry): Eligibility {
        // Repeatable lets the player replay with another character, never with this one (R2.12).
        val played = character.sessions.firstOrNull { adventure.matches(it.session) }
        if (played != null) return Eligibility.AlreadyPlayed(played.date)
        val range = adventure.levelRange
        if (range != null && !range.contains(character.level.level)) {
            return Eligibility.OutsideLevels(character.level.level, range)
        }
        return Eligibility.Eligible
    }

    /**
     * Eligible characters first, then by level, then by name. Names compare by UTF-16 units, where Swift compares
     * Unicode scalars: the two differ only for a name with a character outside the Basic Multilingual Plane.
     */
    private fun compareCandidates(first: Candidate, second: Candidate): Int {
        val isEligible = first.eligibility.isEligible
        if (isEligible != second.eligibility.isEligible) return if (isEligible) -1 else 1
        if (first.character.level.level != second.character.level.level) {
            return first.character.level.level.compareTo(second.character.level.level)
        }
        return first.character.name.compareTo(second.character.name)
    }
}
