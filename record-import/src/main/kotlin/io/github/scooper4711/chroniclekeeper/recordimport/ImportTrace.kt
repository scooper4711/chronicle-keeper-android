package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import kotlinx.serialization.Serializable

/** One value of the record before an import and after it; null where there was none. */
@Serializable
data class Trace<Value : Any>(val before: Value? = null, val after: Value? = null)

/**
 * What an import changed for one character, value by value, old and new. A value that was replaced has both. It is
 * saved in the import's note, so a field's name is part of the saved format.
 */
@Serializable
data class CharacterTrace(
    /** By the purchase's ID. */
    val purchases: Map<String, Trace<Purchase>> = emptyMap(),
    // By the session's key, as the ledger has them.
    val readings: Map<String, Trace<SheetReading>> = emptyMap(),
    val earned: Map<String, Trace<Long>> = emptyMap(),
    val earnedIncome: Map<String, Trace<Long>> = emptyMap(),
    val chronicleNumbers: Map<String, Trace<Int>> = emptyMap(),
    val pregenLevels: Map<String, Trace<Int>> = emptyMap(),
    val replays: Map<String, Trace<Boolean>> = emptyMap(),
    val creditTimings: Map<String, Trace<String>> = emptyMap(),
    /** By both names a correction has: the session's key and its ID. */
    val corrections: Map<String, Trace<SessionOverride>> = emptyMap()
) {
    /** The keys of the sessions the import made. */
    internal val newSessions: List<String>
        get() = readings.filter { (key, trace) -> trace.before == null && UnreportedSheet.idOfKey(key) != null }
            .keys.sorted()

    /**
     * Puts in what an import that was cut short still lacks: a value only where the record has what stood there
     * before. So finishing twice does no harm, and nothing the player changed since is lost.
     */
    fun finished(settings: CharacterSettings): CharacterSettings =
        RecordTable.all.fold(settings) { changed, table -> table.finished(changed, this) }

    /** Without a session of the import, which stays. */
    internal fun without(session: String): CharacterTrace =
        RecordTable.ofSessions.fold(this) { trace, table -> table.traceWithout(session, trace) }

    /** As the app moved the purchases when the session's report arrived. */
    internal fun withPurchasesMoved(from: String, to: String): CharacterTrace = copy(
        purchases = purchases.mapValues { (_, trace) ->
            trace.copy(
                after = trace.after?.let { purchase ->
                    purchase.movedTo(
                        boughtAfter = if (purchase.boughtAfter == from) to else purchase.boughtAfter,
                        soldAfter = if (purchase.soldAfter == from) to else purchase.soldAfter
                    )
                }
            )
        }
    )

    companion object {
        fun between(before: CharacterSettings, after: CharacterSettings): CharacterTrace =
            RecordTable.all.fold(CharacterTrace()) { trace, table -> table.traced(trace, before, after) }
    }
}

/** What an import changed, by the character's number. */
fun tracesBetween(
    before: Map<String, CharacterSettings>,
    after: Map<String, CharacterSettings>
): Map<String, CharacterTrace> = after.filter { (number, settings) -> before[number] != settings }
    .mapValues { (number, settings) -> CharacterTrace.between(before[number] ?: CharacterSettings(), settings) }
