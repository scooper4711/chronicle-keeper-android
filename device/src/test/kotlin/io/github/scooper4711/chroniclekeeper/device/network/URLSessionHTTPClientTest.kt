package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse

/** The Swift's `URLSessionHTTPClientTests`, for the client that takes its place. */
class URLSessionHTTPClientTest {
    private val sites = LocalSites()

    @AfterTest
    fun closeServers() = sites.close()

    /** The Swift looks at its configuration; here the same promises are seen in what a server receives. */
    @Test
    fun configurationKeepsCookiesInMemoryAndIdentifiesTheApp() = runTest {
        val server = sites.start()
        val cached = MockResponse.Builder().addHeader("Set-Cookie", "k=v; Path=/")
            .addHeader("Cache-Control", "max-age=3600").body("first").build()
        server.enqueue(cached)
        server.enqueue(answer("second"))
        val client = sites.client()
        client.send(HttpRequest(sites.address(server)))
        val second = client.send(HttpRequest(sites.address(server)))
        val first = server.takeRequest()
        val next = server.takeRequest()
        assertTrue(" ChronicleKeeperAndroid/" in first.headers["User-Agent"].orEmpty())
        assertTrue("(Tableside Toolkit; +https://www.tablesidetoolkit.com)" in first.headers["User-Agent"].orEmpty())
        assertNull(first.headers["Cookie"])
        assertEquals("k=v", next.headers["Cookie"])
        assertEquals("second", second.text)
    }

    @Test
    fun userAgentNamesTheAppItsVersionAndItsProjectAfterSafari() {
        val agent = OkHttpHttpClient.userAgent("1.4.2")
        assertTrue(agent.startsWith("Mozilla/5.0 "))
        assertTrue(" Chrome/" in agent && " Safari/" in agent)
        assertTrue(
            agent.endsWith(" ChronicleKeeperAndroid/1.4.2 (Tableside Toolkit; +https://www.tablesidetoolkit.com)")
        )
    }

    @Test
    fun theUserAgentHoldsNoDeviceAccountOrPerson() {
        val agent = OkHttpHttpClient.userAgent("1.4.2")
        assertEquals(
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/155.0.0.0 " +
                "Mobile Safari/537.36 ChronicleKeeperAndroid/1.4.2 " +
                "(Tableside Toolkit; +https://www.tablesidetoolkit.com)",
            agent
        )
    }
}
