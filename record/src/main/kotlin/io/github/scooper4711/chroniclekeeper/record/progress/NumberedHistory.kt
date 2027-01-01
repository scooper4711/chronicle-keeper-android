package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.adventures.ChronicleNumbers

// The Chronicle numbers in a character's history (#308 there): the Swift's private extension of `[SessionProgress]`.

/** Each day's sessions in the order of the Chronicle numbers somebody knows; those without a date are one day. */
internal fun List<SessionProgress>.settledByNumber(): List<SessionProgress> =
    ChronicleNumbers.settling(this, day = { it.date.day }, number = { it.knownNumber })
        .map { it.session.copy(countedAfterNumber = it.movedAfter) }

/** Gives every Chronicle its number, oldest first: the known one, or the next in the count. */
internal fun List<SessionProgress>.numbered(): List<SessionProgress> {
    val numbers = ChronicleNumbers.counting(map { ChronicleNumbers.Entry.of(it.knownNumber, isEarned = it.counts) })
    return zip(numbers) { progress, number -> progress.copy(chronicleNumber = number) }
}
