package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth

/** Some settings, and the keys whose values stayed because they were changed since. */
internal data class TakenFrom(val settings: CharacterSettings, val changed: Set<String>)

/**
 * One of the tables an import writes into: where the settings have it and where the trace does. Tracing, finishing and
 * taking back all go through `all`, so a table can't be forgotten in one of them. The Swift names each table in each.
 */
internal class RecordTable<Value : Any>(
    private val values: (CharacterSettings) -> Map<String, Value>,
    private val settingsWith: CharacterSettings.(Map<String, Value>) -> CharacterSettings,
    private val traces: (CharacterTrace) -> Map<String, Trace<Value>>,
    private val traceWith: CharacterTrace.(Map<String, Trace<Value>>) -> CharacterTrace
) {
    /** `trace` with what differs in this table between two states of the settings. */
    fun traced(trace: CharacterTrace, before: CharacterSettings, after: CharacterSettings): CharacterTrace {
        val (old, new) = values(before) to values(after)
        val changed = (old.keys + new.keys).filter { old[it] != new[it] }.sorted()
        return trace.traceWith(changed.associateWith { Trace(old[it], new[it]) })
    }

    fun traceWithout(key: String, trace: CharacterTrace): CharacterTrace = trace.traceWith(traces(trace) - key)

    /** Puts a value in only where the settings still have what stood there before. */
    fun finished(settings: CharacterSettings, trace: CharacterTrace): CharacterSettings {
        val table = values(settings).toMutableMap()
        for ((key, change) in traces(trace)) if (table[key] == change.before) table.put(key, change.after)
        return settings.settingsWith(table)
    }

    /**
     * Takes a value out only where the settings still have what the import put there. What is as it was before is done
     * already, and the keys in `kept` are left alone.
     */
    fun takenBack(settings: CharacterSettings, trace: CharacterTrace, kept: Set<String> = emptySet()): TakenFrom {
        val table = values(settings).toMutableMap()
        val (same, changed) = traces(trace).filter { (key, change) -> key !in kept && table[key] != change.before }
            .entries.partition { (key, change) -> table[key] == change.after }
        for ((key, change) in same) table.put(key, change.before)
        return TakenFrom(settings.settingsWith(table), changed.map { it.key }.toSet())
    }

    /** Whether the player gave this session a value that isn't the import's. */
    fun isTyped(key: String, settings: CharacterSettings, trace: CharacterTrace): Boolean {
        val value = values(settings)[key]
        return value != null && value != traces(trace)[key]?.after
    }

    private fun MutableMap<String, Value>.put(key: String, value: Value?) {
        if (value == null) remove(key) else set(key, value)
    }

    companion object {
        val purchases = ofWealth({ it.purchases }, { copy(purchases = it) }, { it.purchases }, { copy(purchases = it) })
        private val readings =
            ofWealth({ it.sheetReadings }, { copy(sheetReadings = it) }, { it.readings }, { copy(readings = it) })

        /** What a player can type for a session: every table of sessions but the readings. */
        val typed: List<RecordTable<*>> = listOf(
            ofWealth({ it.earned }, { copy(earned = it) }, { it.earned }, { copy(earned = it) }),
            ofWealth(
                { it.earnedIncome }, { copy(earnedIncome = it) }, { it.earnedIncome }, { copy(earnedIncome = it) }
            ),
            ofWealth(
                { it.chronicleNumbers }, { copy(chronicleNumbers = it) },
                { it.chronicleNumbers }, { copy(chronicleNumbers = it) }
            ),
            ofWealth(
                { it.pregenLevels }, { copy(pregenLevels = it) }, { it.pregenLevels }, { copy(pregenLevels = it) }
            ),
            ofWealth({ it.replays }, { copy(replays = it) }, { it.replays }, { copy(replays = it) }),
            ofWealth(
                { it.creditTimings }, { copy(creditTimings = it) }, { it.creditTimings }, { copy(creditTimings = it) }
            ),
            RecordTable({ it.overrides }, { copy(overrides = it) }, { it.corrections }, { copy(corrections = it) })
        )
        val ofSessions: List<RecordTable<*>> = listOf(readings) + typed
        val all: List<RecordTable<*>> = listOf(purchases) + ofSessions

        private fun <Value : Any> ofWealth(
            values: (CharacterWealth) -> Map<String, Value>,
            with: CharacterWealth.(Map<String, Value>) -> CharacterWealth,
            traces: (CharacterTrace) -> Map<String, Trace<Value>>,
            traceWith: CharacterTrace.(Map<String, Trace<Value>>) -> CharacterTrace
        ) = RecordTable({ values(it.wealth) }, { copy(wealth = wealth.with(it)) }, traces, traceWith)
    }
}
