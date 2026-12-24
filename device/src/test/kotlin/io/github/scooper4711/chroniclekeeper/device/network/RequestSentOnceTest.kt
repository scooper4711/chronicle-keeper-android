package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.FormField
import io.github.scooper4711.chroniclekeeper.record.networking.HttpClient
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import io.github.scooper4711.chroniclekeeper.record.networking.RetryPolicy
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.Dns
import okhttp3.Protocol

/**
 * A request leaves once for each `send`, counted where it arrives. OkHttp sends one again by itself when a kept
 * connection closes without an answer, and after some answers: the app's own count of its tries would be wrong. Seen
 * on an emulator with a made-up site that hung up: four sign-ins for the app's two.
 */
class RequestSentOnceTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    @Test
    fun nothingIsSentAgainWhenTheConnectionCloses() = runTest {
        forEachWay { method, protocol -> assertSentOnceAndLost(hangingUp(), method, protocol) }
    }

    /** HTTP/2 can end one request and leave the connection. OkHttp's own retry takes the first as an invitation. */
    @Test
    fun nothingIsSentAgainWhenTheSiteEndsTheStream() = runTest {
        val refused = MockResponse.Builder().onRequestStart(SocketEffect.CloseStream(REFUSED_STREAM)).build()
        val reset = MockResponse.Builder().onResponseStart(SocketEffect.CloseStream(INTERNAL_ERROR)).build()
        for (answer in listOf(refused, reset)) for (method in listOf("POST", "GET")) {
            assertSentOnceAndLost(answer, method, Protocol.H2_PRIOR_KNOWLEDGE)
        }
    }

    /**
     * A GOAWAY: the site closes the connection in an orderly way, with the request under way. This passes with OkHttp's
     * own retry on as well: it is here to keep the count at one, not as proof of the setting.
     */
    @Test
    fun nothingIsSentAgainWhenTheSiteSaysGoodbye() = runTest {
        forEachWay { method, protocol ->
            val goodbye = MockResponse.Builder().onRequestStart(SocketEffect.ShutdownConnection).body("last").build()
            val server = siteThatAnswersThen(protocol, goodbye)
            val client = clientWithAKeptConnection(server, protocol)
            runCatching { client.send(request(method, server)) }
            assertArrived(2, server, "$method, $protocol")
        }
    }

    @Test
    fun nothingIsSentAgainAfterAnAnswerThatInvitesIt() = runTest {
        for (code in listOf(408, 503)) forEachWay { method, protocol ->
            val invitation = MockResponse.Builder().code(code).setHeader("Retry-After", "0").build()
            val server = siteThatAnswersThen(protocol, invitation)
            val response = clientWithAKeptConnection(server, protocol).send(request(method, server))
            assertEquals(code, response.statusCode, "$method, $protocol")
            assertArrived(2, server, "$code, $method, $protocol")
        }
    }

    /** At most five retries reach paizo.com, however a try fails, and each waits a second longer than the last. */
    @Test
    fun aReadThatAlwaysFailsArrivesAsOftenAsThePolicySays() = runTest {
        for (protocol in PROTOCOLS) {
            val server = siteThatAnswersThen(protocol, *Array(20) { hangingUp() })
            val client = clientWithAKeptConnection(server, protocol)
            val waits = mutableListOf<Duration>()
            val policy = RetryPolicy(RetryPolicy.PAIZO.retries, RetryPolicy.PAIZO.step) { waits += it }
            assertFailsWith<ConnectionError> { policy.run { client.send(request("GET", server)) } }
            assertArrived(1 + 6, server, "$protocol")
            assertEquals((1..5).map { it.seconds }, waits)
        }
    }

    /**
     * The site has closed the connection while nothing was sent: the form takes a new one, and arrives. Over HTTP/1.1
     * it fails without the client's own idle time; over HTTP/2 OkHttp notices the closed connection by itself.
     */
    @Test
    fun aFormAfterAQuietWhileTakesANewConnection() = runTest {
        for (protocol in PROTOCOLS) {
            val server = site(protocol)
            server.enqueue(MockResponse.Builder().body("a page").onResponseEnd(SocketEffect.CloseSocket()).build())
            server.enqueue(MockResponse(body = "in"))
            val client = sites.client(settings = sites.settings(idleTimeMillis = 50, protocols = listOf(protocol)))
            client.send(HttpRequest(sites.address(server)))
            Thread.sleep(500)
            assertEquals("in", client.send(request("POST", server)).text, "$protocol")
            assertArrived(2, server, "$protocol")
        }
    }

    @Test
    fun theAppLetsAnIdleConnectionGoAfterFiveSeconds() {
        assertEquals(java.time.Duration.ofSeconds(5), ClientSettings().idleTime)
    }

    /** What OkHttp throws now and then when an HTTP/2 connection closes while the request is written. */
    @Test
    fun aFailureTheLibraryDoesNotNameIsALostConnection() = runTest {
        val settings = ClientSettings(dns = Dns { throw IOException("closed") }, allowsCleartext = true)
        val failure = assertFailsWith<ConnectionError> {
            sites.client(settings = settings).send(HttpRequest("http://${LocalSites.ALPHA}/"))
        }
        assertEquals(ConnectionError(ConnectionError.Code.NetworkConnectionLost), failure)
    }

    private fun hangingUp(): MockResponse = MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()

    /** The app's policy tries again after a lost connection, so the client has to call it one. */
    private suspend fun assertSentOnceAndLost(answer: MockResponse, method: String, protocol: Protocol) {
        val server = siteThatAnswersThen(protocol, answer)
        val client = clientWithAKeptConnection(server, protocol)
        val failure = assertFailsWith<ConnectionError>("$method, $protocol") { client.send(request(method, server)) }
        assertTrue(RetryPolicy.isPassing(failure), "$failure, $method, $protocol")
        assertArrived(2, server, "$method, $protocol")
    }

    /** Waits for `count` requests, and then for a quiet moment: the server may count one just after it answers. */
    private fun assertArrived(count: Int, server: MockWebServer, message: String) {
        val arrived = (1..count).count { server.takeRequest(5, TimeUnit.SECONDS) != null }
        assertEquals(count, arrived, message)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS), "one more, $message")
    }

    private suspend fun forEachWay(check: suspend (method: String, protocol: Protocol) -> Unit) {
        for (method in listOf("POST", "GET")) for (protocol in PROTOCOLS) check(method, protocol)
    }

    private fun site(protocol: Protocol): MockWebServer = sites.start { it.protocols = listOf(protocol) }

    /** Answers the first request, which leaves a connection open, then with `answers`, and then as always. */
    private fun siteThatAnswersThen(protocol: Protocol, vararg answers: MockResponse): MockWebServer =
        site(protocol).apply {
            enqueue(MockResponse(body = "a page"))
            answers.forEach(::enqueue)
            repeat(3) { enqueue(MockResponse(body = "another answer")) }
        }

    private suspend fun clientWithAKeptConnection(server: MockWebServer, protocol: Protocol): HttpClient =
        sites.client(settings = sites.settings(readTimeoutMillis = 1_000, protocols = listOf(protocol)))
            .also { it.send(HttpRequest(sites.address(server))) }

    private fun request(method: String, server: MockWebServer): HttpRequest =
        if (method == "GET") HttpRequest(sites.address(server))
        else HttpRequest.postAjaxForm(sites.address(server, "/form"), listOf(FormField("zzz", SAMPLE_PASSWORD)))

    private companion object {
        /** HTTP/2 is what paizo.com speaks; without TLS the client has to know that beforehand. */
        val PROTOCOLS = listOf(Protocol.H2_PRIOR_KNOWLEDGE, Protocol.HTTP_1_1)

        /** HTTP/2's own codes. The first says that the request was not processed. */
        const val REFUSED_STREAM = 7
        const val INTERNAL_ERROR = 2
    }
}
