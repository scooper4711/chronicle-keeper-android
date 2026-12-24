package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest

/** A step that stumbles is tried again, at most 5 times, after 1 to 5 seconds (#156, R9.8). */
class RetryPolicyTest {
    @Test
    fun aStepThatStumblesIsTriedAgainWithLongerWaits() = runTest {
        val waits = Waits()
        val tries = Tries()
        val made = policy(waits).run { tries.next(failing = 2, error = pageChanged) }
        assertEquals(3, made)
        assertEquals(listOf(1.seconds, 2.seconds), waits.all)
    }

    @Test
    fun aLimitedPolicyRetriesAtMostItsLimitWithTheSameWaits() = runTest {
        val waits = Waits()
        val tries = Tries()
        assertFailsWith<ParsingError> {
            policy(waits).limited(to = 1).run { tries.next(failing = 99, error = pageChanged) }
        }
        assertEquals(2, tries.made)
        assertEquals(listOf(1.seconds), waits.all)
        assertEquals(5, policy(waits).limited(to = 9).retries)
    }

    @Test
    fun itGivesUpAfterFiveRetries() = runTest {
        val waits = Waits()
        val tries = Tries()
        assertFailsWith<ParsingError> { policy(waits).run { tries.next(failing = 99, error = pageChanged) } }
        assertEquals(6, tries.made)
        assertEquals(listOf(1, 2, 3, 4, 5).map { it.seconds }, waits.all)
    }

    @Test
    fun failuresThatWontPassAreNotRetried() = runTest {
        val errors = listOf<Exception>(
            OrganizedPlayError.SignInRejected(""),
            OrganizedPlayError.SignInChanged("a captcha"),
            OrganizedPlayError.NoCredentials(),
            ConnectionError(ConnectionError.Code.NotConnectedToInternet),
            HttpStatusError("Reading the Summary tab", 403)
        )
        for (error in errors) {
            val waits = Waits()
            val tries = Tries()
            val thrown = assertFailsWith<Exception>("$error") {
                policy(waits).run { tries.next(failing = 99, error = error) }
            }
            assertEquals(error, thrown, "$error")
            assertEquals(1, tries.made, "$error")
            assertTrue(waits.all.isEmpty(), "$error")
        }
    }

    @Test
    fun passingFailuresAreRetried() {
        val errors = listOf<Exception>(
            pageChanged,
            HttpStatusError("Reading the Summary tab", 503),
            OrganizedPlayError.SignInPageMissing(),
            ConnectionError(ConnectionError.Code.TimedOut),
            ConnectionError(ConnectionError.Code.NetworkConnectionLost)
        )
        for (error in errors) {
            assertTrue(RetryPolicy.isPassing(error), "$error")
        }
    }

    @Test
    fun thePolicyForPaizoIsFiveRetriesASecondApart() {
        assertEquals(5, RetryPolicy.PAIZO.retries)
        assertEquals(5.seconds, RetryPolicy.PAIZO.wait(5))
        assertEquals(0, RetryPolicy.NONE.retries)
    }

    /** The Summary tab fails once with a server error, then comes back as itself: the refresh goes through. */
    @Test
    fun aRefreshGetsPastAPageThatFailsOnce() = runTest {
        val stub = signedInStub()
        val summary = Fixture.text("summary")
        val tries = Tries()
        stub.on("myAccount/player") {
            val made = tries.next(failing = 0, error = pageChanged)
            HttpResponse(summary.toByteArray(Charsets.UTF_8), statusCode = if (made == 1) 503 else 200)
        }
        val waits = Waits()
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore(), retry = policy(waits))
        val snapshot = client.fetchAccount()
        assertEquals(9, snapshot.characters.size)
        assertEquals(2, tries.made)
        assertEquals(listOf(1.seconds), waits.all)
    }

    /**
     * The Swift's `URLError` cases, as the real client raises them: a connection that couldn't be made and an answer
     * that isn't HTTP pass too; a failed name lookup, a refused address and any other failure don't.
     */
    @Test
    fun eachConnectionFailureThatPassesIsRetried() {
        val passing = listOf(
            ConnectionError(ConnectionError.Code.CannotConnectToHost),
            ConnectionError(ConnectionError.Code.BadServerResponse),
            SocketTimeoutException("timeout"),
            ProtocolException("Unexpected status line")
        )
        for (error in passing) assertTrue(RetryPolicy.isPassing(error), "$error")
        val lasting = listOf(
            ConnectionError(ConnectionError.Code.CannotFindHost),
            ConnectionError(ConnectionError.Code.BadUrl),
            ConnectionError(ConnectionError.Code.Other),
            IOException("disk full"),
            IllegalStateException("a bug")
        )
        for (error in lasting) assertFalse(RetryPolicy.isPassing(error), "$error")
    }

    /** A cancellation is the asker's own, or a timeout's: it is never a failure that passes, nor retried. */
    @Test
    fun aCancellationIsNeverRetried() = runTest {
        assertFalse(RetryPolicy.isPassing(CancellationException("gave up")))
        val waits = Waits()
        val tries = Tries()
        assertFailsWith<CancellationException> {
            policy(waits).run { tries.next(failing = 99, error = CancellationException("gave up")) }
        }
        assertEquals(1, tries.made)
        assertTrue(waits.all.isEmpty())
    }

    /** A step canceled while it waits to try again isn't tried again, even when the wait doesn't notice. */
    @Test
    fun aCancellationDuringTheWaitEndsTheRetries() = runTest {
        val tries = Tries()
        val waiting = CompletableDeferred<Unit>()
        lateinit var step: kotlinx.coroutines.Deferred<Int>
        val policy = RetryPolicy(retries = 5, step = 1.seconds) {
            step.cancel()
            waiting.complete(Unit)
        }
        step = async { policy.run { tries.next(failing = 99, error = pageChanged) } }
        waiting.await()
        assertFailsWith<CancellationException> { step.await() }
        assertEquals(1, tries.made)
    }

    /** The default wait is a real one, on the coroutine's clock. */
    @Test
    fun theDefaultWaitIsTheBackoffItself() = runTest {
        val tries = Tries()
        val made = RetryPolicy(retries = 2, step = 1.seconds).run { tries.next(failing = 2, error = pageChanged) }
        assertEquals(3, made)
        assertEquals(3_000, testScheduler.currentTime)
    }

    private fun policy(waits: Waits) = RetryPolicy(retries = 5, step = 1.seconds) { waits.add(it) }

    /** Records each wait instead of sleeping. */
    private class Waits {
        private val list = mutableListOf<Duration>()
        val all: List<Duration>
            get() = synchronized(list) { list.toList() }

        fun add(wait: Duration) {
            synchronized(list) { list += wait }
        }
    }

    /** Counts tries, failing with `error` for the first `failing` of them. */
    private class Tries {
        private var count = 0
        val made: Int
            @Synchronized get() = count

        @Synchronized
        fun next(failing: Int, error: Exception): Int {
            count += 1
            if (count <= failing) throw error
            return count
        }
    }

    private companion object {
        val pageChanged = ParsingError("Reading the Summary tab", "no table")
    }
}
