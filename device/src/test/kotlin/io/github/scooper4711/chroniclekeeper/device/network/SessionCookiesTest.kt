package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/**
 * The client's sessions (#44): a fresh one starts without the cookies of a session already signed in as someone else
 * and keeps its own to itself, and a forgotten one sends no cookie again.
 */
class SessionCookiesTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    @Test
    fun aFreshSessionHasCookiesOfItsOwn() = runTest {
        val server = sites.start()
        server.enqueue(cookieAnswer("session=someone-else; Path=/"))
        server.enqueue(cookieAnswer("session=checking; Path=/"))
        server.enqueue(answer())
        server.enqueue(answer())
        val working = sites.client()
        working.send(HttpRequest(sites.address(server)))
        val fresh = working.freshSession()
        fresh.send(HttpRequest(sites.address(server)))
        fresh.send(HttpRequest(sites.address(server, "/check")))
        working.send(HttpRequest(sites.address(server, "/next")))
        server.takeRequest()
        assertNull(server.takeRequest().headers["Cookie"])
        assertEquals("session=checking", server.takeRequest().headers["Cookie"])
        assertEquals("session=someone-else", server.takeRequest().headers["Cookie"])
    }

    @Test
    fun aForgottenSessionSendsNoCookie() = runTest {
        val server = sites.start()
        server.enqueue(cookieAnswer("session=abc; Path=/"))
        server.enqueue(answer())
        val client = sites.client()
        client.send(HttpRequest(sites.address(server)))
        client.forgetSession()
        client.send(HttpRequest(sites.address(server, "/next")))
        server.takeRequest()
        assertNull(server.takeRequest().headers["Cookie"])
    }
}
