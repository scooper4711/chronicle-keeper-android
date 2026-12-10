package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.FormField
import io.github.scooper4711.chroniclekeeper.record.networking.HttpMethod
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The password goes only to the hosts a request with a body may go to, and no redirect takes it anywhere else. */
class PasswordGateTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    private fun signIn(url: String): HttpRequest =
        HttpRequest.postAjaxForm(url, listOf(FormField("zzz", SAMPLE_PASSWORD)))

    @Test
    fun aPostToAHostOutsideTheBodyHostsReachesNoServer() = runTest {
        val alpha = sites.start()
        val gamma = sites.start()
        val failure = assertFailsWith<ConnectionError> {
            sites.client().send(signIn(sites.address(gamma, name = LocalSites.GAMMA)))
        }
        assertEquals(ConnectionError(ConnectionError.Code.BadUrl), failure)
        assertEquals(0, alpha.requestCount + gamma.requestCount)
        assertNoPassword(failure.toString() + failure.message)
    }

    @Test
    fun aPostWithoutABodyIsHeldToTheSameHosts() = runTest {
        val gamma = sites.start()
        val request = HttpRequest(sites.address(gamma, name = LocalSites.GAMMA), HttpMethod.Post)
        assertFailsWith<ConnectionError> { sites.client().send(request) }
        assertEquals(0, gamma.requestCount)
    }

    @Test
    fun theHostIsTheOneTheLibraryReads() = runTest {
        val server = sites.start()
        val port = server.port
        // Where a login or a backslash would let two readers take different hosts, the library's reading decides.
        val addresses = listOf(
            "http://gamma.example.org\\@alpha.example.org:$port/x",
            "http://alpha.example.org@gamma.example.org:$port/x",
            "http://alpha.example.org.gamma.example.org:$port/x",
            "http://ALPHA.example.org.:$port/x"
        )
        for (address in addresses) {
            assertFailsWith<ConnectionError>("address $address") { sites.client().send(signIn(address)) }
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun aPostToAHostInTheSetIsSentWhateverTheCaseOfItsName() = runTest {
        val server = sites.start()
        server.enqueue(answer("signed in"))
        val client = sites.client(bodyHosts = setOf("ALPHA.example.org"))
        val response = client.send(signIn("http://Alpha.Example.Org:${server.port}/form"))
        assertEquals("signed in", response.text)
        assertEquals("zzz=$SAMPLE_PASSWORD", server.takeRequest().body?.utf8())
    }

    @Test
    fun aRedirectOfAPostToAnotherHostSendsTheOtherServerNothing() = runTest {
        val alpha = sites.start()
        val beta = sites.start()
        for (code in listOf(307, 308, 301, 302, 303)) {
            alpha.enqueue(redirect(code, sites.address(beta, "/stolen", LocalSites.BETA)))
        }
        val client = sites.client(bodyHosts = setOf(LocalSites.ALPHA, LocalSites.BETA))
        for (code in listOf(307, 308, 301, 302, 303)) {
            val response = client.send(signIn(sites.address(alpha)))
            // Not followed: the redirect itself is the answer, which the client's caller reports as an error.
            assertEquals(code, response.statusCode)
        }
        assertEquals(0, beta.requestCount)
        assertEquals(5, alpha.requestCount)
    }

    @Test
    fun aRedirectOfAPostToAnotherPortOfTheSameHostIsNotFollowed() = runTest {
        val alpha = sites.start()
        val other = sites.start()
        alpha.enqueue(redirect(307, sites.address(other, "/stolen")))
        val response = sites.client().send(signIn(sites.address(alpha)))
        assertEquals(307, response.statusCode)
        assertEquals(0, other.requestCount)
    }

    @Test
    fun aRedirectOfAPostToTheSameOriginKeepsTheBodyOnA307() = runTest {
        val server = sites.start()
        server.enqueue(redirect(307, "/again"))
        server.enqueue(answer("done"))
        val response = sites.client().send(signIn(sites.address(server, "/first")))
        assertEquals("done", response.text)
        assertEquals(sites.address(server, "/again"), response.finalURL)
        assertEquals("zzz=$SAMPLE_PASSWORD", server.takeRequest().body?.utf8())
        val second = server.takeRequest()
        assertEquals("POST", second.method)
        assertEquals("zzz=$SAMPLE_PASSWORD", second.body?.utf8())
    }

    @Test
    fun aRedirectOfAPostToTheSameOriginSendsNoBodyOnA303() = runTest {
        val server = sites.start()
        server.enqueue(redirect(303, "/result"))
        server.enqueue(answer("result"))
        val response = sites.client().send(signIn(sites.address(server, "/first")))
        assertEquals("result", response.text)
        server.takeRequest()
        val second = server.takeRequest()
        assertEquals("GET", second.method)
        assertEquals(0, second.bodySize)
        assertNull(second.headers["Content-Type"])
        assertEquals("XMLHttpRequest", second.headers["X-Requested-With"])
    }

    @Test
    fun aRedirectOfAGetIsFollowedToAnotherHost() = runTest {
        val alpha = sites.start()
        val beta = sites.start()
        alpha.enqueue(redirect(302, sites.address(beta, "/there", LocalSites.BETA)))
        beta.enqueue(answer("arrived"))
        val response = sites.client().send(HttpRequest(sites.address(alpha, "/here")))
        assertEquals("arrived", response.text)
        assertEquals(sites.address(beta, "/there", LocalSites.BETA), response.finalURL)
        assertEquals("beta.example.org:${beta.port}", beta.takeRequest().headers["Host"])
    }

    @Test
    fun aRedirectWithoutALocationOrToNothingUsableIsTheAnswer() = runTest {
        val server = sites.start()
        server.enqueue(answer(code = 302))
        server.enqueue(redirect(302, "mailto:player@example.com"))
        val client = sites.client()
        assertEquals(302, client.send(HttpRequest(sites.address(server))).statusCode)
        assertEquals(302, client.send(HttpRequest(sites.address(server))).statusCode)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun aRedirectThatNeverEndsIsAFailure() = runTest {
        val server = sites.start()
        repeat(25) { server.enqueue(redirect(302, "/loop")) }
        val failure = assertFailsWith<ConnectionError> { sites.client().send(HttpRequest(sites.address(server))) }
        assertEquals(ConnectionError(ConnectionError.Code.Other), failure)
        assertEquals(21, server.requestCount)
    }

    @Test
    fun aRedirectKeepsTheCookiesOfEachHop() = runTest {
        val server = sites.start()
        server.enqueue(
            mockwebserver3.MockResponse.Builder().code(302).addHeader("Location", "/next")
                .addHeader("Set-Cookie", "hop=1; Path=/").build()
        )
        server.enqueue(answer())
        sites.client().send(HttpRequest(sites.address(server)))
        server.takeRequest()
        assertEquals("hop=1", server.takeRequest().headers["Cookie"])
    }

    private fun assertNoPassword(text: String) =
        assertFalse(SAMPLE_PASSWORD in text || "example.org" in text || "localhost" in text, "a message held a secret")

    @Test
    fun noFailureQuotesThePasswordTheAddressOrTheLibrarysText() = runTest {
        val client = sites.client()
        val refusals: List<suspend () -> Any> = listOf(
            { client.send(signIn("http://gamma.example.org:1/$SAMPLE_PASSWORD")) },
            { OkHttpHttpClient("1.0", setOf(LocalSites.ALPHA)).send(signIn("http://alpha.example.org:1/x")) }
        )
        for (refusal in refusals) {
            val failure = assertFailsWith<ConnectionError> { refusal() }
            assertNoPassword(failure.toString() + failure.message + failure.cause)
            assertTrue(failure.cause == null && failure.suppressed.isEmpty())
        }
    }
}
