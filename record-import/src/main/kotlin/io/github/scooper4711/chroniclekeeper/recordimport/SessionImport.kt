package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.EventDates
import java.time.Instant

/** Works out what the lines of one sessions.csv change. */
internal class SessionImport(record: ImportRecord, private val now: Instant) {
    private val roster = record.roster

    fun step(lines: List<SessionLine>): ImportStep {
        val sorted = CharacterSorter(roster.characters).sort(lines)
        val steps = sorted.byCharacter.map { (character, own) ->
            CharacterSessions(character, roster.eventDates).step(own, now)
        }
        return ImportStep(sorted.stopped + steps.flatMap { it.reports }, steps.flatMap { it.changes })
    }
}

/** A line and the session it is for. */
private class FoundSession(val line: SessionLine, val change: SessionChange) {
    val isNew: Boolean
        get() = change.reading != null
}

/** The same for one character. */
private class CharacterSessions(private val character: CharacterRecord, eventDates: EventDates) {
    private val calculator = ProgressCalculator(character.campaign, eventDates)
    private val reports = mutableListOf<LineReport>()
    private var count = character.sessions.size

    fun step(lines: List<SessionLine>, now: Instant): ImportStep {
        val finder = SessionFinder(character, now)
        val found = lines.mapNotNull { line ->
            stopping(line) {
                line.row.troubles.firstOrNull()?.let { throw LineStop(it) }
                FoundSession(line, finder.change(line))
            }
        }
        val conflicts = SessionConflicts(found, character)
        val filled = found.mapNotNull { session ->
            stopping(session.line) {
                conflicts.check(session)
                if (session.isNew) makeRoom()
                filled(session)
            }
        }
        val change = CharacterChange(character.id, sessions = filled.filterNot { it.isEmpty })
        return ImportStep(reports, listOf(change).filterNot { it.isEmpty })
    }

    /** What `work` gives; null when the line goes no further, which is reported. */
    private fun <Value : Any> stopping(line: SessionLine, work: () -> Value): Value? = try {
        work()
    } catch (stop: LineStop) {
        report(line, stop.outcome)
        null
    }

    private fun makeRoom() {
        if (count >= ImportLimits.PER_CHARACTER) throw LineStop(CharacterSorter.TOO_MANY)
        count += 1
    }

    private fun filled(session: FoundSession): SessionChange {
        val filler = SessionFiller(session.change, character.settings, calculator)
        filler.fill(session.line.row, character.campaign)
        val outcome = when {
            session.isNew -> LineOutcome.Adds
            filler.filled.isEmpty() -> LineOutcome.IsThere
            else -> LineOutcome.Fills(filler.filled.toList())
        }
        report(session.line, outcome, filler.notes.toList())
        return filler.change
    }

    private fun report(line: SessionLine, outcome: LineOutcome, notes: List<LineNote> = emptyList()) {
        reports.add(line.report(outcome).copy(character = character.id, notes = notes))
    }
}

/** What two lines of one character can't both have: a session, an adventure played once, or a Chronicle's number. */
private class SessionConflicts(found: List<FoundSession>, character: CharacterRecord) {
    private val numbers = character.settings.wealth.chronicleNumbers
    private val linesBySession = counts(found.filterNot { it.isNew }.map { it.change.key })
    private val newByAdventure =
        counts(found.filterNot { it.line.answer.isAnother }.mapNotNull { it.change.reading?.code })
    private val linesByNumber =
        counts(found.filter { it.change.key !in numbers }.mapNotNull { it.line.row.knownChronicle.value })
    private val sessionByNumber: Map<Int, String>

    init {
        val listed = character.sessions.map { it.session.keyWithinCharacter }.toSet()
        // The first key of a number two sessions have, so that it is the same each time.
        sessionByNumber = numbers.filterKeys { it in listed }.entries.sortedByDescending { it.key }
            .associate { (key, number) -> number to key }
    }

    fun check(session: FoundSession) {
        val change = session.change
        if (lines(session) > 1) throw LineStop(WaitReason.SeveralLines(change.session.adventure.shownTitle))
        // A number the player typed in the app stays, whatever the line says.
        val number = session.line.row.knownChronicle.value?.takeIf { change.key !in numbers } ?: return
        if (linesByNumber.getValue(number) > 1) throw LineStop(WaitReason.SameNumberTwice(number))
        sessionByNumber[number]?.let { throw LineStop(WaitReason.NumberTaken(number, it)) }
    }

    /** How many lines are for this session, or for this new adventure. */
    private fun lines(session: FoundSession): Int = when {
        !session.isNew -> linesBySession.getValue(session.change.key)
        session.line.answer.isAnother -> 1
        else -> newByAdventure[session.change.reading?.code] ?: 1
    }

    private fun <Value : Any> counts(values: List<Value>): Map<Value, Int> = values.groupingBy { it }.eachCount()
}
