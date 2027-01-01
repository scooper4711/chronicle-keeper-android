package io.github.scooper4711.chroniclekeeper.record.networking

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Told how many requests a reading of paizo.com will make, as the reader finds out, and of each answer. May be called
 * from any thread.
 */
interface RequestTally {
    /** More requests are coming: the reader learned of them, as a further page of sessions or a sign-in. */
    fun expect(count: Int)

    /** An answer came back. */
    fun received()

    /**
     * What the calls are waiting on, such as a retry or a slow answer, for the status bar; null when nothing is.
     * It has no default, so every tally that shows a bar is sure to hear of it.
     */
    fun note(text: String?)
}

/**
 * How many requests a refresh expects, and how many have been answered; and what the calls are waiting on, so a slow
 * paizo.com doesn't look like a hung app (#158).
 */
data class RequestCount(val expected: Int = 0, val answered: Int = 0, val note: String? = null) {
    /** The share answered, from 0 to 1; 0 before anything is expected. */
    val fraction: Double
        get() = if (expected > 0) minOf(1.0, answered.toDouble() / expected) else 0.0
}

/**
 * How far a refresh has read paizo.com, for its progress bar (R1.18). The number expected grows as the reader learns
 * of more pages, so the bar can step back a little when it does.
 *
 * The Swift's is an observable class on the main actor; here the count is a `StateFlow` that the screens collect,
 * and each change is one atomic update, so the client may tell it from any thread.
 */
class RefreshProgress : RequestTally {
    private val current = MutableStateFlow(RequestCount())

    /** The count as it changes. */
    val state: StateFlow<RequestCount> = current.asStateFlow()

    val expected: Int
        get() = current.value.expected

    val answered: Int
        get() = current.value.answered

    val fraction: Double
        get() = current.value.fraction

    /** What the calls are waiting on, so a slow paizo.com doesn't look like a hung app (#158). */
    val note: String?
        get() = current.value.note

    override fun expect(count: Int) {
        current.update { it.copy(expected = it.expected + count) }
    }

    override fun received() {
        current.update { it.copy(answered = it.answered + 1, expected = maxOf(it.expected, it.answered + 1)) }
    }

    override fun note(text: String?) {
        current.update { it.copy(note = text) }
    }

    /** Starts over, for a new refresh. */
    fun reset() {
        current.value = RequestCount()
    }
}
