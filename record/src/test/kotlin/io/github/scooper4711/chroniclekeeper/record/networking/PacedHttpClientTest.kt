package io.github.scooper4711.chroniclekeeper.record.networking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Answers after a short wait, failing when asked to, and notes how many requests were ever under way at once. */
private class SlowHttpClient(private val failing: Set<String> = emptySet()) : CookielessHttpClient {
    private val lock = Any()
    private var running = 0
    private var mostAtOnce = 0
    private val order = mutableListOf<String>()

    override suspend fun send(request: HttpRequest): HttpResponse {
        val name = request.url.substringAfterLast("/")
        synchronized(lock) {
            running += 1
            mostAtOnce = maxOf(mostAtOnce, running)
            order += name
        }
        delay(20.milliseconds)
        synchronized(lock) { running -= 1 }
        if (name in failing) throw ConnectionError(ConnectionError.Code.TimedOut)
        return html(name)
    }

    val snapshot: Pair<Int, List<String>>
        get() = synchronized(lock) { mostAtOnce to order.toList() }
}

/** Notes each pause asked for, without waiting it out. */
private class PauseRecorder {
    private val lock = Any()
    private val pauses = mutableListOf<Duration>()

    val sleep: suspend (Duration) -> Unit = { pause -> synchronized(lock) { pauses += pause } }

    val recorded: List<Duration>
        get() = synchronized(lock) { pauses.toList() }
}

private fun request(name: String): HttpRequest = HttpRequest("file:///$name")

/** A paced client whose pauses are recorded, on the test's virtual clock. */
private fun TestScope.pacedClient(base: HttpClient, pauses: PauseRecorder): PacedHttpClient =
    PacedHttpClient(base, Pacing(sleep = pauses.sleep, timeSource = testScheduler.timeSource))

class PacedHttpClientTest {
    @Test
    fun theFirstRequestGoesAtOnceAndTheNextWaitsThePause() = runTest {
        val pauses = PauseRecorder()
        val client = pacedClient(SlowHttpClient(), pauses)
        client.send(request("a"))
        assertTrue(pauses.recorded.isEmpty())
        client.send(request("b"))
        val pause = pauses.recorded.first()
        // How much of the pause is left depends on how long the test took in between, on a busy machine too.
        assertTrue(pause > Duration.ZERO && pause <= PacedHttpClient.PAUSE, "pause $pause")
    }

    @Test
    fun requestsAskedForAtOnceGoOneAtATime() = runTest {
        val base = SlowHttpClient()
        val client = PacedHttpClient(base, Pacing(pause = Duration.ZERO, timeSource = testScheduler.timeSource))
        val first = async { client.send(request("a")) }
        val second = async { client.send(request("b")) }
        val third = async { client.send(request("c")) }
        listOf(first, second, third).forEach { it.await() }
        assertEquals(1, base.snapshot.first)
        assertEquals(3, base.snapshot.second.size)
    }

    @Test
    fun aFailedRequestStillLetsTheNextOneThrough() = runTest {
        val pauses = PauseRecorder()
        val client = pacedClient(SlowHttpClient(failing = setOf("a")), pauses)
        assertFailsWith<ConnectionError> { client.send(request("a")) }
        assertEquals("b", client.send(request("b")).text)
        assertEquals(1, pauses.recorded.size)
    }

    @Test
    fun requestsGoInTheOrderTheyCame() = runTest {
        val base = SlowHttpClient()
        val client = PacedHttpClient(base, Pacing(timeSource = testScheduler.timeSource))
        val sent = listOf("a", "b", "c", "d").map { name -> async { client.send(request(name)) } }
        sent.forEach { it.await() }
        assertEquals(listOf("a", "b", "c", "d"), base.snapshot.second)
    }

    @Test
    fun thePauseIsMeasuredFromWhenTheLastRequestFinished() = runTest {
        val clock = TestTimeSource()
        val pauses = PauseRecorder()
        val base = object : CookielessHttpClient {
            override suspend fun send(request: HttpRequest): HttpResponse {
                clock += 300.milliseconds // a slow answer: the pause starts after it, not when it was sent
                return html("ok")
            }
        }
        val client = PacedHttpClient(base, Pacing(sleep = pauses.sleep, timeSource = clock))
        client.send(request("a"))
        clock += 200.milliseconds
        client.send(request("b"))
        assertEquals(listOf(300.milliseconds), pauses.recorded)
        clock += 600.milliseconds
        client.send(request("c"))
        assertEquals(listOf(300.milliseconds), pauses.recorded, "no pause once it has passed")
    }

    @Test
    fun aRequestCanceledWhileItWaitsAtTheGateLeavesItFree() = runTest {
        val answer = CompletableDeferred<HttpResponse>()
        val sent = mutableListOf<String>()
        val base = object : CookielessHttpClient {
            override suspend fun send(request: HttpRequest): HttpResponse {
                sent += request.url.substringAfterLast("/")
                return if (sent.size == 1) answer.await() else html("later")
            }
        }
        val client = PacedHttpClient(base, Pacing(sleep = {}, timeSource = testScheduler.timeSource))
        val first = async { client.send(request("a")) }
        runCurrent()
        val waiting = async { client.send(request("b")) }
        runCurrent()
        waiting.cancel()
        answer.complete(html("first"))
        assertEquals("first", first.await().text)
        assertEquals("later", client.send(request("c")).text)
        assertEquals(listOf("a", "c"), sent)
        assertTrue(waiting.isCancelled)
    }

    @Test
    fun aRequestCanceledInFlightLeavesTheGateFree() = runTest {
        val sent = mutableListOf<String>()
        val pauses = PauseRecorder()
        val base = object : CookielessHttpClient {
            override suspend fun send(request: HttpRequest): HttpResponse {
                sent += request.url.substringAfterLast("/")
                if (sent.size == 1) awaitCancellation()
                return html("answered")
            }
        }
        val client = pacedClient(base, pauses)
        val inFlight = async { client.send(request("a")) }
        runCurrent()
        inFlight.cancel()
        assertEquals("answered", client.send(request("b")).text)
        assertEquals(listOf("a", "b"), sent)
        assertTrue(inFlight.isCancelled)
        assertEquals(1, pauses.recorded.size, "a request that was sent counts as finished when it is canceled")
    }

    @Test
    fun aRequestCanceledDuringThePauseIsNeverSent() = runTest {
        val base = SlowHttpClient()
        val client = PacedHttpClient(
            base,
            Pacing(sleep = { awaitCancellation() }, timeSource = testScheduler.timeSource)
        )
        client.send(request("a"))
        val pausing = async { client.send(request("b")) }
        runCurrent()
        pausing.cancel()
        runCurrent()
        assertTrue(pausing.isCancelled)
        assertEquals(listOf("a"), base.snapshot.second)
    }
}
