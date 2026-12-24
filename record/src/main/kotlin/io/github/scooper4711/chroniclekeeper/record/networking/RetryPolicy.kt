package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/**
 * How a step that reads paizo.com is tried again when the site stumbles (#156, R9.8): paizo.com often fails for a
 * moment, and a second try nearly always works. A step is a request and the reading of its answer, such as a tab
 * read and parsed, a PDF, or the sign-in.
 *
 * Only failures that pass are retried: a dropped or slow connection, an HTTP 5xx, an outage page, and a page that
 * can't be read. Never a refused email address and password (trying again could lock the account), a sign-in that
 * changed, missing credentials or being offline. Chronicle Keeper only reads, so no step can have saved anything on
 * paizo.com; a step that could must never be retried, since it might then be done twice.
 *
 * A retry is a request like any other: it goes through the client's `PacedHttpClient`, so paizo.com still gets one
 * call at a time, with its pause between calls.
 */
class RetryPolicy(
    /** At most this many tries after the first. */
    val retries: Int,
    /** The wait before the first retry; each one after waits a step longer. */
    val step: Duration,
    /** Waits out the backoff; tests pass one that only records it. */
    private val sleep: suspend (Duration) -> Unit = { delay(it) }
) {
    /** The same policy with at most `retries` retries, as for the POST of a password the user just typed (#196). */
    fun limited(to: Int): RetryPolicy = RetryPolicy(minOf(retries, to), step, sleep)

    /** The wait before retry number `retry` (from 1). */
    fun wait(retry: Int): Duration = step * retry

    /**
     * Runs `body`, and runs it again after a wait for each failure that passes, at most `retries` more times.
     * `onRetry` hears of each retry, with its number and its wait, before the wait.
     *
     * A cancellation is never retried: it is rethrown at once, and one that comes during the wait ends the retries
     * after it (the Swift's `Task.checkCancellation`), even with a `sleep` that doesn't notice it.
     */
    suspend fun <T> run(
        onRetry: suspend (retry: Int, wait: Duration) -> Unit = { _, _ -> },
        body: suspend () -> T
    ): T {
        var retry = 0
        while (true) {
            try {
                return body()
            } catch (error: Exception) {
                if (error is CancellationException || retry >= retries || !isPassing(error)) throw error
                retry += 1
                onRetry(retry, wait(retry))
                sleep(wait(retry))
                currentCoroutineContext().ensureActive()
            }
        }
    }

    companion object {
        /** The suite's rule for paizo.com: at most 5 retries, after 1, 2, 3, 4 and 5 seconds. */
        val PAIZO = RetryPolicy(retries = 5, step = 1.seconds)

        /** No retries, as in tests that want a failure at once. */
        val NONE = RetryPolicy(retries = 0, step = Duration.ZERO)

        /**
         * True for a failure that a later try may not meet. A sign-in paizo.com answers in a way the app can't follow
         * (a captcha, a form leading elsewhere, a page that may say the account is locked) is never pushed against.
         *
         * The Swift's `URLError` cases are `ConnectionError` codes here, which the real client raises (any other
         * `IOException` is read the way the failure messages read it, through `ConnectionError.from`):
         * - `.timedOut` is `TimedOut`: OkHttp's read, connect or call timeout (`SocketTimeoutException`,
         *   `InterruptedIOException`).
         * - `.networkConnectionLost` is `NetworkConnectionLost`: a `SocketException` or `EOFException` mid-call.
         * - `.cannotConnectToHost` is `CannotConnectToHost`: a `ConnectException`, `NoRouteToHostException`, or a
         *   server that closed the connection before the whole answer came.
         * - `.badServerResponse` is `BadServerResponse`: OkHttp's `ProtocolException` (an answer that isn't HTTP).
         *
         * Being offline (`NotConnectedToInternet`) is never retried, nor a host that isn't found, nor a refused
         * address. A cancellation is never a failure that passes, a timeout's included.
         */
        fun isPassing(error: Throwable): Boolean {
            if (error is OrganizedPlayError.SignInChanged) return false
            if (FailureMessage.isSiteChange(error)) return true
            return when (error) {
                is CancellationException -> false
                is HttpStatusError -> error.status >= 500
                is OrganizedPlayError.SignInPageMissing -> true
                is IOException -> ConnectionError.from(error).code in passingCodes
                else -> false
            }
        }

        private val passingCodes = setOf(
            ConnectionError.Code.TimedOut,
            ConnectionError.Code.NetworkConnectionLost,
            ConnectionError.Code.CannotConnectToHost,
            ConnectionError.Code.BadServerResponse
        )
    }
}
