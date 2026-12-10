package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.FormField
import io.github.scooper4711.chroniclekeeper.record.networking.HttpMethod
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import okhttp3.Call
import okhttp3.EventListener

class OkHttpHttpClientTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    @Test
    fun readsTheAnswerWhole() = runTest {
        val server = sites.start()
        server.enqueue(answer("some bytes", code = 201))
        val response = sites.client().send(HttpRequest(sites.address(server, "/page")))
        assertEquals(201, response.statusCode)
        assertContentEquals("some bytes".toByteArray(), response.data)
        assertEquals(sites.address(server, "/page"), response.finalURL)
    }

    @Test
    fun cookiesOneAnswerSetsGoOnToThatHostOnly() = runTest {
        val alpha = sites.start()
        val beta = sites.start()
        alpha.enqueue(cookieAnswer("session=abc; Path=/"))
        alpha.enqueue(answer())
        beta.enqueue(answer())
        val client = sites.client()
        client.send(HttpRequest(sites.address(alpha)))
        client.send(HttpRequest(sites.address(alpha, "/next")))
        client.send(HttpRequest(sites.address(beta, name = LocalSites.BETA)))
        assertNull(alpha.takeRequest().headers["Cookie"])
        assertEquals("session=abc", alpha.takeRequest().headers["Cookie"])
        assertNull(beta.takeRequest().headers["Cookie"])
    }

    @Test
    fun nothingIsCached() = runTest {
        val server = sites.start()
        server.enqueue(cacheable("one"))
        server.enqueue(cacheable("two"))
        val client = sites.client()
        val first = client.send(HttpRequest(sites.address(server)))
        val second = client.send(HttpRequest(sites.address(server)))
        assertEquals("one", first.text)
        assertEquals("two", second.text)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun everyRequestNamesTheApp() = runTest {
        val server = sites.start()
        server.enqueue(answer())
        sites.client().send(HttpRequest(sites.address(server), headers = mapOf("user-agent" to "Something Else/9")))
        val agent = server.takeRequest().headers["User-Agent"]
        assertEquals(OkHttpHttpClient.userAgent("1.0"), agent)
    }

    @Test
    fun theCallersHeadersGoOnAndTheContentTypeComesFromTheBody() = runTest {
        val server = sites.start()
        server.enqueue(answer())
        val fields = listOf(FormField("a", "b c"))
        sites.client().send(HttpRequest.postAjaxForm(sites.address(server, "/form"), fields))
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("XMLHttpRequest", recorded.headers["X-Requested-With"])
        assertEquals("application/x-www-form-urlencoded; charset=UTF-8", recorded.headers["Content-Type"])
        assertEquals("a=b+c", recorded.body?.utf8())
    }

    @Test
    fun aRawSpaceIsEncodedAndAnEscapeStays() = runTest {
        val server = sites.start()
        server.enqueue(answer())
        sites.client().send(HttpRequest(sites.address(server, "/a b/c%2Fd?x=1 2&y=%2F")))
        assertEquals("/a%20b/c%2Fd?x=1%202&y=%2F", server.takeRequest().target)
    }

    @Test
    fun anAddressThatIsNotHttpsIsRefusedBeforeAnythingIsSent() = runTest {
        val server = sites.start()
        // The client the app has: no cleartext, and no way to ask for it from outside the module.
        val client = OkHttpHttpClient("1.0", setOf(LocalSites.ALPHA))
        val addresses = listOf(sites.address(server), "ftp://alpha.example.org/", "not an address", "", "https://")
        for (address in addresses) {
            val failure = assertFailsWith<ConnectionError>("address $address") { client.send(HttpRequest(address)) }
            assertEquals(ConnectionError(ConnectionError.Code.BadUrl), failure)
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun aCanceledCoroutineCancelsItsCall() = runTest {
        val events = CanceledCalls()
        val server = sites.start()
        server.enqueue(MockResponse.Builder().headersDelay(20, TimeUnit.SECONDS).build())
        val client = sites.client(settings = sites.settings(listener = events))
        val request = async(Dispatchers.IO) {
            client.send(HttpRequest(sites.address(server)))
        }
        assertTrue(server.takeRequest(10, TimeUnit.SECONDS) != null, "the request never arrived")
        request.cancel()
        assertFailsWith<CancellationException> { request.await() }
        assertTrue(events.awaitCanceled(), "the call was not canceled")
    }

    @Test
    fun aGetWithABodyIsRefused() = runTest {
        val server = sites.start()
        val request = HttpRequest(sites.address(server), HttpMethod.Get, body = "x".toByteArray())
        val failure = assertFailsWith<ConnectionError> { sites.client().send(request) }
        assertEquals(ConnectionError(ConnectionError.Code.Other), failure)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun aHeaderTheLibraryRefusesIsAFailureThatQuotesNothing() = runTest {
        val server = sites.start()
        val request = HttpRequest(sites.address(server), headers = mapOf("X-Test" to "line\nbreak"))
        val failure = assertFailsWith<ConnectionError> { sites.client().send(request) }
        assertEquals(ConnectionError(ConnectionError.Code.Other), failure)
        assertTrue("break" !in failure.toString() && "break" !in failure.message.orEmpty())
        assertEquals(0, server.requestCount)
    }

    private fun cacheable(body: String) =
        MockResponse.Builder().addHeader("Cache-Control", "max-age=3600").body(body).build()

    /** A cookie the way a server sends it. */
    private fun cookieAnswer(cookie: String) =
        MockResponse.Builder().addHeader("Set-Cookie", cookie).body("ok").build()

    /** Remembers when a call was canceled. */
    private class CanceledCalls : EventListener() {
        private val canceled = CountDownLatch(1)

        override fun canceled(call: Call) = canceled.countDown()

        fun awaitCanceled(): Boolean = canceled.await(10, TimeUnit.SECONDS)
    }
}
