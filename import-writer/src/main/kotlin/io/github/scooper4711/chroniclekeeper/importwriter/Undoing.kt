package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.recordimport.ReportedImport
import io.github.scooper4711.chroniclekeeper.recordimport.TakeBack
import io.github.scooper4711.chroniclekeeper.recordimport.withReportedAside

/** What the record becomes when an import is finished or taken back. It writes nothing. */
internal class Undoing(private val store: CharacterStore, private val note: ImportNote) {
    data class Result(val settings: Map<String, CharacterSettings>, val taken: TakenBack)

    private val now = store.allSettings.value
    private val aside = note.characters.withReportedAside(now, ChronicleLibrary::pendingFile)

    /** With what was still missing. A reported session is there already. */
    fun finished(): Map<String, CharacterSettings> =
        now + aside.traces.mapValues { (number, trace) -> trace.finished(now[number] ?: CharacterSettings()) }

    fun takenBack(): Result {
        val settings = now.toMutableMap()
        val purchases = mutableListOf<TakenBack.Kept>()
        val sessions = aside.reported.map(::nameOf).toMutableList()
        for ((number, trace) in aside.traces.toSortedMap()) {
            val listed = sessionsOf(number)
            val withPdf = listed.filter { it.id in store.chronicleFiles.value }.map { it.keyWithinCharacter }.toSet()
            val back = TakeBack.of(trace, now[number] ?: CharacterSettings(), withPdf::contains)
            settings[number] = back.settings
            purchases += back.changedPurchases.map { TakenBack.Kept(number, it) }
            val names = back.changedSessions.map { titleOf(it, listed) }.distinct().sorted()
            sessions += names.map { TakenBack.Kept(number, it) }
        }
        return Result(settings, TakenBack(note, purchases, sessions))
    }

    private fun nameOf(reported: ReportedImport) =
        TakenBack.Kept(reported.character, titleOf(reported.key, sessionsOf(reported.character)))

    private fun titleOf(key: String, listed: List<PlayedSession>): String =
        listed.firstOrNull { it.keyWithinCharacter == key || it.id == key }?.adventure?.shownTitle ?: key

    private fun sessionsOf(number: String): List<PlayedSession> =
        store.roster.value.characters.firstOrNull { it.id == number }?.sessions.orEmpty().map { it.session }
}
