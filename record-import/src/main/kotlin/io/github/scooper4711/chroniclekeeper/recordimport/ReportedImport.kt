package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet

/** A session that an import made and that paizo.com has reported since. */
data class ReportedImport(
    val character: String,
    /** Its key by now. */
    val key: String
)

/** An import's traces without the sessions reported since, and those sessions. */
data class TracesAside(val traces: Map<String, CharacterTrace>, val reported: List<ReportedImport>)

/**
 * Sets aside the sessions that paizo.com has reported since (R1.15). Their purchases are followed to where the app
 * moved them. `pendingFile` names the file of a session by the character's number and its ID.
 */
fun Map<String, CharacterTrace>.withReportedAside(
    settings: Map<String, CharacterSettings>,
    pendingFile: (String, String) -> String
): TracesAside {
    val reported = mutableListOf<ReportedImport>()
    val traces = mapValues { (number, trace) ->
        val gone = trace.newSessions.filter { settings[number]?.wealth?.sheetReadings?.get(it) == null }
        gone.fold(trace) { changed, key ->
            val id = UnreportedSheet.idOfKey(key).orEmpty()
            val found = reportOf(pendingFile(number, id), settings) ?: return@fold changed
            reported += found
            val aside = changed.without(key)
            // On another character, the purchases stayed where they were.
            if (found.character == number) aside.withPurchasesMoved(key, found.key) else aside
        }
    }
    return TracesAside(traces, reported)
}

/** The reading that moved says where its file waited, whether or not there was one. */
private fun reportOf(pendingFile: String, settings: Map<String, CharacterSettings>): ReportedImport? =
    settings.firstNotNullOfOrNull { (character, kept) ->
        kept.wealth.sheetReadings.entries.firstOrNull { it.value.pendingFile == pendingFile }
            ?.let { ReportedImport(character, it.key) }
    }
