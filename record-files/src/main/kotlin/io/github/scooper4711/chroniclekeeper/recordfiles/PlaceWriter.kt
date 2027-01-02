package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import java.time.Instant
import java.time.ZoneId

/** Writes where a purchase belongs, twice: for people, and as the exact session for a restore. */
internal class PlaceWriter(character: CharacterRecord) {
    private val places: Map<String, String>

    init {
        val seen = mutableSetOf<String>()
        // Oldest first, as an adventure's number means the first time it was played.
        places = character.sessions.reversed().associate { progress ->
            val code = AdventureClassifier.code(progress.session.adventure)
            val isFirst = code != null && seen.add(code)
            val place = if (code != null && isFirst) ScenarioText.text(code) else PaizoDay.text(progress.date.day)
            progress.session.keyWithinCharacter to place
        }
    }

    /** Empty for a session paizo.com no longer lists: only its ID is known. */
    fun text(key: String): String = if (key.isEmpty()) LedgerPlace.START_WORD else places[key].orEmpty()

    companion object {
        fun id(key: String): String = key.ifEmpty { LedgerPlace.START_WORD }

        fun key(id: String): String = if (id.equals(LedgerPlace.START_WORD, ignoreCase = true)) "" else id
    }
}

/** The day a session was played on, as paizo.com dates it: midnight on the United States' west coast. */
internal object PaizoDay {
    private val zone: ZoneId = ZoneId.of("America/Los_Angeles")

    /** Empty for a session without a date. */
    fun text(moment: Instant?): String = moment?.let { SheetDay.text(it, zone) }.orEmpty()
}
