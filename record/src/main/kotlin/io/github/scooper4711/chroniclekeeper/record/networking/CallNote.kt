package io.github.scooper4711.chroniclekeeper.record.networking

import kotlin.time.Duration

/** What the status bar says while the calls wait on paizo.com (#158). */
internal object CallNote {
    const val SLOW = "Waiting for paizo.com, which is slow to answer\u2026"

    /** While the retry waits. */
    fun retrying(number: Int, retries: Int, wait: Duration): String {
        val seconds = wait.inWholeSeconds
        val after = if (seconds == 1L) "1 second" else "$seconds seconds"
        return "paizo.com stumbled. Trying again in $after ($number of $retries)\u2026"
    }

    /** Once the wait is over and the retry is under way. */
    fun retrying(number: Int, retries: Int): String = "paizo.com stumbled. Trying again ($number of $retries)\u2026"
}
