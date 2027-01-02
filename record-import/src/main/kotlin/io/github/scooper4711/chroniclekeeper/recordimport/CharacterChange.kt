package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase

/**
 * The exact values an import writes for one character. `appliedTo` is the only way in, for the preview's own
 * reckoning as well as for writing.
 */
data class CharacterChange(
    /** The character's number, as the app has it. */
    val character: String,
    val sessions: List<SessionChange> = emptyList(),
    /** The purchases that are new. */
    val added: List<Purchase> = emptyList(),
    /** Purchases the app has, whole, with what was empty filled in. */
    val filled: List<Purchase> = emptyList()
) {
    internal val isEmpty: Boolean
        get() = sessions.isEmpty() && added.isEmpty() && filled.isEmpty()

    /** With what a later file brings for the same character. */
    internal fun followedBy(later: CharacterChange): CharacterChange {
        val isNew = (added + later.added).map { it.id }.toSet()
        val (ofNew, ofOld) = later.filled.partition { it.id in isNew }
        val replaced = ofNew.associateBy { it.id }
        return copy(
            sessions = sessions + later.sessions,
            added = (added + later.added).map { replaced[it.id] ?: it },
            filled = filled + ofOld
        )
    }

    fun appliedTo(settings: CharacterSettings): CharacterSettings {
        val withSessions = sessions.fold(settings) { changed, session -> session.appliedTo(changed) }
        val purchases = (added + filled).associateBy { it.id }
        val wealth = withSessions.wealth
        return withSessions.copy(wealth = wealth.copy(purchases = wealth.purchases + purchases))
    }
}

/** What one session gets. Null leaves what the app has. */
data class SessionChange(
    val session: PlayedSession,
    /** For a session paizo.com doesn't list yet: what makes the app show it. */
    val reading: SheetReading? = null,
    val earned: Long? = null,
    val earnedIncome: Long? = null,
    val chronicleNumber: Int? = null,
    val replay: Boolean? = null,
    val pregenLevel: Int? = null,
    val creditTiming: String? = null,
    /** The whole correction, with the part the player had already. */
    val correction: SessionOverride? = null
) {
    internal val key: String
        get() = session.keyWithinCharacter

    internal val isEmpty: Boolean
        get() = this == SessionChange(session)

    internal fun appliedTo(settings: CharacterSettings): CharacterSettings {
        val changed = settings.copy(wealth = appliedTo(settings.wealth))
        return if (correction == null) changed else changed.withOverride(correction, session)
    }

    private fun appliedTo(wealth: CharacterWealth): CharacterWealth = wealth.copy(
        sheetReadings = wealth.sheetReadings.with(reading),
        earned = wealth.earned.with(earned),
        earnedIncome = wealth.earnedIncome.with(earnedIncome),
        chronicleNumbers = wealth.chronicleNumbers.with(chronicleNumber),
        replays = wealth.replays.with(replay),
        pregenLevels = wealth.pregenLevels.with(pregenLevel),
        creditTimings = wealth.creditTimings.with(creditTiming)
    )

    private fun <Value : Any> Map<String, Value>.with(value: Value?): Map<String, Value> =
        if (value == null) this else this + (key to value)
}
