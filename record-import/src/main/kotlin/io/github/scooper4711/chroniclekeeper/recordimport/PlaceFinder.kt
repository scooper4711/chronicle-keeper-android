package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerOrder
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import io.github.scooper4711.chroniclekeeper.recordfiles.Cell
import io.github.scooper4711.chroniclekeeper.recordfiles.FileAnswers
import io.github.scooper4711.chroniclekeeper.recordfiles.LedgerPlace
import io.github.scooper4711.chroniclekeeper.recordfiles.PaizoDay
import io.github.scooper4711.chroniclekeeper.recordfiles.PurchasesFile
import io.github.scooper4711.chroniclekeeper.recordfiles.trouble
import java.time.LocalDate

/** Finds the session that a file's Bought After or Sold After means for one character. */
internal class PlaceFinder(character: CharacterRecord) {
    /** One of the two columns of a line, with its ID and what the player answered. */
    class Question(
        val column: PurchasesFile.Heading,
        val cell: Cell<LedgerPlace>,
        val id: Cell<String>,
        val answer: String?,
        /** For a sale: where the purchase is, which it can't come before. */
        val notBefore: String? = null
    ) {
        /** Nothing says it was sold. */
        val isEmpty: Boolean
            get() = answer == null && id.value == null && (cell == Cell.Empty || cell == Cell.Missing)
    }

    /** A place, and the number it was found by when the app only counted that. */
    data class Found(val landing: Landing, val countedNumber: Int? = null)

    val order: LedgerOrder = WealthLedger(character).order

    /** Oldest first. */
    private val plays = character.sessions.reversed()
    private val byKey = plays.reversed().associateBy { it.key }

    fun landing(key: String): Landing {
        val play = byKey[key] ?: return START
        return Landing(key, play.session.adventure.shownTitle, play.date.day?.let(PaizoDay::text))
    }

    fun landingOfCounted(number: Int): Landing? =
        plays.firstOrNull { it.chronicleNumber == number }?.let { landing(it.key) }

    fun isListed(key: String): Boolean = order.contains(key)

    fun place(asked: Question): Found {
        val found = unchecked(asked)
        val key = found.landing.key
        if (order.isLocked(key)) throw LineStop(WaitReason.DoesNotCount(found.landing.title))
        if (order.position(key) < earliest(asked)) throw LineStop(WaitReason.SoldBeforeBought)
        return found
    }

    private fun earliest(asked: Question): Int = asked.notBefore?.let(order::position) ?: 0

    private fun unchecked(asked: Question): Found {
        val chosen = asked.answer?.takeIf(::isListed)
        if (chosen != null) return Found(landing(chosen))
        asked.cell.trouble(asked.column, FileAnswers.Question.DayOrder)?.let { throw LineStop(it) }
        val id = asked.id.value ?: return found(asked)
        return byID(LedgerPlace.key(id), asked)
    }

    private fun byID(key: String, asked: Question): Found {
        if (!isListed(key)) {
            // Without the readable column, "empty" would quietly mean the starting gold.
            if (asked.cell.value == null) throw LineStop(WaitReason.PlaceUnknown(asked.column.heading))
            return found(asked)
        }
        if (!agrees(asked, key)) throw LineStop(WaitReason.DiffersFromID(asked.column.heading))
        return Found(landing(key))
    }

    /** Two adventures of one day are both "that day", and an empty cell says nothing against the ID. */
    private fun agrees(asked: Question, key: String): Boolean {
        val place = asked.cell.value ?: return true
        if (place is LedgerPlace.Day && landing(key).day == place.day.toString()) return true
        return try {
            found(asked).landing.key == key
        } catch (nowhere: LineStop) {
            false
        }
    }

    private fun found(asked: Question): Found = when (val place = asked.cell.value) {
        null, LedgerPlace.Start -> Found(START)
        is LedgerPlace.Chronicle -> chronicle(place.number)
        is LedgerPlace.Adventure -> Found(adventure(place.code, earliest(asked)))
        is LedgerPlace.Day -> Found(upTo(place.day))
    }

    private fun upTo(day: LocalDate): Landing {
        // ISO days sort as text. A session without a day stands before all others (`ProgressCalculator.history`).
        val last = plays.lastOrNull { !isLocked(it) && PaizoDay.text(it.date.day) <= day.toString() }
        return (last?.let { landing(it.key) } ?: START).copy(upTo = day.toString())
    }

    private fun chronicle(number: Int): Found {
        val fits = plays.filter { it.chronicleNumber == number }
        if (fits.size > 1) throw LineStop(WaitReason.SeveralChronicles(number))
        val play = fits.firstOrNull() ?: throw LineStop(WaitReason.NoSuchChronicle(number, lastNumber()))
        return Found(landing(play.key), countedNumber = number.takeIf { play.knownNumber == null })
    }

    private fun lastNumber(): Int = plays.mapNotNull { it.chronicleNumber }.maxOrNull() ?: 0

    /** The first play; for a sale, the first that isn't before the purchase. */
    private fun adventure(code: String, earliest: Int): Landing {
        val all = plays.filter { AdventureClassifier.code(it.session.adventure) == code }
        val first = all.firstOrNull() ?: throw LineStop(WaitReason.NotPlayed(code))
        return landing((all.firstOrNull { !isLocked(it) && order.position(it.key) >= earliest } ?: first).key)
    }

    private fun isLocked(play: SessionProgress): Boolean = order.isLocked(play.key)

    private val SessionProgress.key: String
        get() = session.keyWithinCharacter

    private companion object {
        val START = Landing(key = "", title = "")
    }
}
