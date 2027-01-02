package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.storage.SecondInstantSerializer
import io.github.scooper4711.chroniclekeeper.recordimport.CharacterChange
import io.github.scooper4711.chroniclekeeper.recordimport.CharacterTrace
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

/**
 * What an import did, for finishing it or taking it back. It stays on this device: it is in none of the app's own
 * backups and not in Android's.
 */
@ConsistentCopyVisibility
@Serializable
data class ImportNote internal constructor(
    /** The Organized Play number of the player whose characters it changed. */
    internal val player: String,
    @Serializable(with = SecondInstantSerializer::class)
    val date: Instant,
    /** How many purchases were added or filled in, and how many sessions. */
    val purchases: Int,
    val sessions: Int,
    internal val characters: Map<String, CharacterTrace>
) {
    internal companion object {
        fun of(changes: List<CharacterChange>, characters: Map<String, CharacterTrace>, now: Instant) = ImportNote(
            player = changes.firstOrNull()?.let { playerOf(it.character) }.orEmpty(),
            date = now.truncatedTo(ChronoUnit.SECONDS),
            purchases = changes.sumOf { change -> (change.added + change.filled).distinctBy { it.id }.size },
            sessions = changes.sumOf { change ->
                change.sessions.distinctBy { it.session.keyWithinCharacter }.size
            },
            characters = characters
        )

        /** "123456" of "123456-2001". */
        fun playerOf(character: String): String = character.substringBefore('-')
    }
}
