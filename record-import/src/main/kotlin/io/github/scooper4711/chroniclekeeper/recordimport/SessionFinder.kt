package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.adventures.AdventureCode
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.recordfiles.Cell
import io.github.scooper4711.chroniclekeeper.recordfiles.SessionsFile
import io.github.scooper4711.chroniclekeeper.recordfiles.SessionsFile.Heading
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToLong

internal typealias SessionLine = AskedLine<SessionsFile.Row>

internal val SessionsFile.Row.names: AskedLine.Names
    get() {
        val code = when (val cell = scenario) {
            is Cell.Value -> AdventureCode.title(cell.value)
            is Cell.Unreadable -> cell.text
            is Cell.Ambiguous -> cell.text
            Cell.Missing, Cell.Empty -> ""
        }
        val text = listOf(code, title.value.orEmpty()).filter { it.isNotEmpty() }.joinToString(" ")
        return AskedLine.Names(number, character, text)
    }

/**
 * Finds which of a character's sessions a line is for, before the chronicle sheets are matched: that matching leaves
 * out a session that has a sheet already, and an import's gold belongs there too.
 */
internal class SessionFinder(private val character: CharacterRecord, private val now: Instant) {
    private class Known(val progress: SessionProgress, val entry: AdventureEntry) {
        val session: PlayedSession
            get() = progress.session
    }

    private val known = character.sessions.map { Known(it, AdventureEntry(it.session.adventure, character.campaign)) }

    /** The change it starts, still without values. A new session has a reading, as one made from a chronicle sheet. */
    fun change(line: SessionLine): SessionChange {
        val chosen = line.answer.session?.let(::session) ?: session(UnreportedSheet.key(line.ownID))
        if (chosen != null) return SessionChange(chosen)
        val adventure = AdventureEntry(adventure(line), character.campaign)
        named(line, adventure)?.let { return SessionChange(it) }
        val plays = if (adventure.title.isEmpty()) emptyList() else known.filter { it.entry.isSameAdventure(adventure) }
        if (plays.isEmpty() || line.answer.isAnother) return newSession(line, adventure.code)
        return SessionChange(nearest(plays, line.row.date.value).session)
    }

    private fun session(key: String): PlayedSession? =
        known.firstOrNull { it.session.keyWithinCharacter == key }?.session

    /** The session the line's ID names, when the character has it. */
    private fun named(line: SessionLine, adventure: AdventureEntry): PlayedSession? {
        val named = known.firstOrNull { it.session.keyWithinCharacter == line.row.sessionID.value } ?: return null
        if (adventure.title.isNotEmpty() && !named.entry.isSameAdventure(adventure)) {
            throw LineStop(WaitReason.DiffersFromID(Heading.Scenario.heading))
        }
        return named.session
    }

    /** By its number, which the title can hold too; by its title when it has none. */
    private fun adventure(line: SessionLine): AdventureReference {
        val code = line.answer.adventure?.let(AdventureCode::typed) ?: line.row.scenario.value
        val title = code?.let(AdventureCode::title) ?: line.row.title.value.orEmpty()
        return AdventureReference(productID = "", title = title, summary = "")
    }

    /**
     * A character plays an adventure once for credit, so a single play is meant whatever its date. Of several, as
     * with a Replay, the nearest is, unless two are equally near.
     */
    private fun nearest(plays: List<Known>, day: LocalDate?): Known {
        if (plays.size == 1) return plays.single()
        val date = day?.let { SheetDay.date("$it") }
        val nearest = if (date == null) emptyList() else plays.groupBy { days(it, date) }.minByOrNull { it.key }?.value
        return nearest?.singleOrNull()
            ?: throw LineStop(WaitReason.SeveralSessions(plays.map { it.session.keyWithinCharacter }))
    }

    /** How many days lie between; rounded, as a day has 23 hours when the clocks go forward. */
    private fun days(play: Known, date: Instant): Long {
        val day = play.progress.date.day ?: return Long.MAX_VALUE
        return (abs(Duration.between(date, day).seconds) / SECONDS_PER_DAY).roundToLong()
    }

    /** A session paizo.com doesn't list yet, which becomes the real one when it is reported (R1.15). */
    private fun newSession(line: SessionLine, code: String): SessionChange {
        if (code.isEmpty()) throw LineStop(WaitReason.NeedsAdventure(line.names.text))
        if (seasonZero.matches(code)) throw LineStop(LineRefusal.NoAdventure)
        val day = line.row.date.value ?: throw LineStop(WaitReason.Missing(Heading.Date.heading))
        // As the Apple app saves it, so that both give the same record.
        val reading = SheetReading(
            code = code, source = SheetReading.Source.Recognized, playedOn = "$day", addedAt = now,
            origin = SheetReading.SPREADSHEET
        )
        return SessionChange(UnreportedSheet.session(line.ownID, reading, character.summary), reading)
    }

    private companion object {
        const val SECONDS_PER_DAY = 86_400.0
        val seasonZero = Regex("0+-[0-9]+")
    }
}
