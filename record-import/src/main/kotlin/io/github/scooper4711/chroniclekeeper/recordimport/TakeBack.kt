package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.purchaseCount
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSheet

/** What taking an import back leaves of one character. */
data class TakeBack(
    val settings: CharacterSettings,
    /** The names of the purchases that stay. */
    val changedPurchases: List<String>,
    /** The keys of the sessions something stays for; for a correction, the session's ID. */
    val changedSessions: Set<String>
) {
    companion object {
        /**
         * Undoes what an import did to one character, where the record still has what the import put there. What was
         * changed since stays. What is as it was before the import is done already, so taking back twice does no harm.
         *
         * `hasPdf` says whether the session with this key has a chronicle sheet's file, which isn't from an import.
         */
        fun of(trace: CharacterTrace, settings: CharacterSettings, hasPdf: (String) -> Boolean): TakeBack {
            val (withoutPurchases, kept) = RecordTable.purchases.takenBack(settings, trace)
            val names = kept.sorted().mapNotNull { settings.wealth.purchases[it]?.name }
            val (staying, going) = trace.newSessions.filter { it in withoutPurchases.wealth.sheetReadings }
                .partition { hasPdf(it) || isInUse(it, withoutPurchases, trace) }
            // As the app deletes such a session.
            val withoutSessions = going.fold(withoutPurchases) { changed, key -> changed.takeSheet(key).settings }
            val inUse = staying.toSet()
            val rest = RecordTable.ofSessions.fold(TakenFrom(withoutSessions, inUse)) { taken, table ->
                val next = table.takenBack(taken.settings, trace, inUse)
                TakenFrom(next.settings, taken.changed + next.changed)
            }
            return TakeBack(rest.settings, names, rest.changed)
        }

        /**
         * Whether the player did something with a session that only the import made, so that it can't go: something
         * bought or sold after it, a value typed for it, or its chronicle sheet read.
         */
        private fun isInUse(key: String, settings: CharacterSettings, trace: CharacterTrace): Boolean =
            settings.wealth.purchaseCount(key) > 0 ||
                settings.wealth.sheetReadings[key].withoutCatalog() != trace.readings[key]?.after.withoutCatalog() ||
                RecordTable.typed.any { it.isTyped(key, settings, trace) }

        /** The adventure's name and levels come from a catalog later, by themselves. */
        private fun SheetReading?.withoutCatalog(): SheetReading? = this?.copy(title = null, levels = null)
    }
}
