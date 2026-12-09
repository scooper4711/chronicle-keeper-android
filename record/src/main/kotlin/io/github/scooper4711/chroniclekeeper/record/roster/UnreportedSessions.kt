package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Completes the reading kept for an unreported sheet with what its session is made from: when it was added, the
 * day played (today unless the user chose one) and, while its number is the same, the name and levels looked up
 * for its adventure. Returns the completed copy; the Swift changes the reading in place.
 */
fun SheetReading.completedUnreported(earlier: SheetReading?, now: Instant = Instant.now()): SheetReading =
    copy(
        // Whole seconds, rounded toward the past, so the date reads back equal from every file and record it is
        // saved in.
        addedAt = earlier?.addedAt ?: now.truncatedTo(ChronoUnit.SECONDS),
        playedOn = playedOn ?: earlier?.playedOn ?: SheetDay.text(now),
        title = if (earlier != null && earlier.code == code) earlier.title else title,
        levels = if (earlier != null && earlier.code == code) earlier.levels else levels
    )

/** Builds each character's unreported sessions from the readings kept for them. */
internal class UnreportedSessions(sessions: List<PlayedSession>) {
    /**
     * The adventures paizo.com's sessions name, by campaign and code: another character's session of the same
     * adventure gives its title, levels and product as paizo.com has them.
     */
    private val known: Map<String, AdventureReference> = knownAdventures(sessions)

    /** The character's unreported sessions, the one added last first, as paizo.com lists the newest first. */
    fun sessions(character: CharacterSummary, settings: CharacterSettings): List<PlayedSession> =
        settings.wealth.sheetReadings.entries
            .mapNotNull { (key, reading) -> UnreportedSheet.idOfKey(key)?.let { Sheet(it, reading) } }
            // Newest first, and for one moment the greater ID first. Swift compares the IDs by Unicode scalars and
            // Kotlin by UTF-16 units: the same for these IDs, which are hexadecimal or UUID text.
            .sortedWith(compareByDescending<Sheet> { it.reading.addedAt ?: Instant.MIN }.thenByDescending { it.id })
            .map { sheet ->
                val adventure = sheet.reading.code?.let { known[key(character.campaign, it)] }
                UnreportedSheet.session(sheet.id, sheet.reading, character, adventure)
            }

    private class Sheet(val id: String, val reading: SheetReading)

    private companion object {
        fun knownAdventures(sessions: List<PlayedSession>): Map<String, AdventureReference> {
            val known = mutableMapOf<String, AdventureReference>()
            for (session in sessions) {
                val code = AdventureClassifier.code(session.adventure) ?: continue
                known.getOrPut(key(session.campaign, code)) { session.adventure }
            }
            return known
        }

        fun key(campaign: Campaign, code: String): String = "${campaign.shortName}|$code"
    }
}
