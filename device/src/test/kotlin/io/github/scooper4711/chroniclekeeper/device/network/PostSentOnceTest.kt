package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.FormField
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect

/**
 * A form with the password leaves once for each `send`. OkHttp sends a request again by itself when a kept connection
 * closes without an answer, and after some answers, so the app's own count of its tries would be wrong. Seen on an
 * emulator, with a made-up site that hung up: four sign-ins for the app's two.
 */
class PostSentOnceTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    @Test
    fun aFormIsNotSentAgainWhenAKeptConnectionCloses() = runTest {
        val server = siteThatAnswersThen(
            MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()
        )
        assertFailsWith<ConnectionError> { postAfterAGet(server) }
        assertEquals(listOf("GET", "POST"), methods(server))
    }

    @Test
    fun aFormIsNotSentAgainAfterARequestTimeout() = runTest {
        val server = siteThatAnswersThen(MockResponse.Builder().code(408).build())
        assertEquals(408, postAfterAGet(server))
        assertEquals(listOf("GET", "POST"), methods(server))
    }

    @Test
    fun aFormIsNotSentAgainWhenTheSiteSaysToRetryAtOnce() = runTest {
        val server = siteThatAnswersThen(MockResponse.Builder().code(503).setHeader("Retry-After", "0").build())
        assertEquals(503, postAfterAGet(server))
        assertEquals(listOf("GET", "POST"), methods(server))
    }

    /** A page may be asked for again: nothing is sent with it, and a kept connection closes often. */
    @Test
    fun aPageIsAskedForAgainWhenAKeptConnectionCloses() = runTest {
        val server = siteThatAnswersThen(
            MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()
        )
        val client = sites.client()
        client.send(HttpRequest(sites.address(server)))
        assertEquals(200, client.send(HttpRequest(sites.address(server))).statusCode)
        assertEquals(listOf("GET", "GET", "GET"), methods(server))
    }

    /** Answers the first request, which leaves a connection open, the second with `answer`, and then as always. */
    private fun siteThatAnswersThen(answer: MockResponse): MockWebServer = sites.start().apply {
        enqueue(MockResponse(body = "a page"))
        enqueue(answer)
        repeat(3) { enqueue(MockResponse(body = "another answer")) }
    }

    private suspend fun postAfterAGet(server: MockWebServer): Int {
        val client = sites.client()
        client.send(HttpRequest(sites.address(server)))
        val form = listOf(FormField("zzz", "sample-password"))
        return client.send(HttpRequest.postAjaxForm(sites.address(server, "/form"), form)).statusCode
    }

    private fun methods(server: MockWebServer): List<String> =
        List(server.requestCount) { server.takeRequest().method.orEmpty() }
}
