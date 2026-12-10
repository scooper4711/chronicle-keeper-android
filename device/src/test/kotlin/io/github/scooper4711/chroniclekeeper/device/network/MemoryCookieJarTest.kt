package io.github.scooper4711.chroniclekeeper.device.network

import kotlin.test.Test
import kotlin.test.assertEquals
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl

class MemoryCookieJarTest {
    private var now = System.currentTimeMillis()
    private val jar = MemoryCookieJar { now }
    private val alpha = "https://alpha.example.org/dir/page".toHttpUrl()
    private val beta = "https://beta.example.org/".toHttpUrl()

    private fun save(url: okhttp3.HttpUrl, vararg headers: String) =
        jar.saveFromResponse(url, headers.mapNotNull { Cookie.parse(url, it) })

    private fun sent(url: okhttp3.HttpUrl): List<String> =
        jar.loadForRequest(url).map { "${it.name}=${it.value}" }

    @Test
    fun aHostsOwnCookieGoesToThatHostOnly() {
        save(alpha, "a=1; Path=/")
        assertEquals(listOf("a=1"), sent(alpha))
        assertEquals(emptyList(), sent(beta))
    }

    @Test
    fun aCookieWithADomainGoesToItsHosts() {
        // Built, not parsed: parsing a Domain needs OkHttp's list of public suffixes, which only an app has.
        val cookie = Cookie.Builder().name("d").value("1").domain("example.org").path("/").build()
        jar.saveFromResponse(alpha, listOf(cookie))
        assertEquals(listOf("d=1"), sent(alpha))
        assertEquals(listOf("d=1"), sent(beta))
        assertEquals(emptyList(), sent("https://example.com/".toHttpUrl()))
    }

    @Test
    fun aNewerCookieOfTheSameNameReplacesTheOlder() {
        save(alpha, "a=1; Path=/")
        save(alpha, "a=2; Path=/")
        save(alpha, "a=3; Path=/other")
        assertEquals(listOf("a=2"), sent(alpha))
        assertEquals(listOf("a=3", "a=2"), sent("https://alpha.example.org/other/x".toHttpUrl()))
    }

    @Test
    fun anExpiredCookieIsDroppedAndAMaxAgeOfZeroDeletes() {
        save(alpha, "short=1; Path=/; Max-Age=10", "long=1; Path=/")
        assertEquals(listOf("short=1", "long=1"), sent(alpha))
        now += 11_000
        assertEquals(listOf("long=1"), sent(alpha))
        save(alpha, "long=1; Path=/; Max-Age=0")
        assertEquals(emptyList(), sent(alpha))
    }

    @Test
    fun aSecureCookieIsNotSentOverHttp() {
        save(alpha, "s=1; Path=/; Secure")
        assertEquals(listOf("s=1"), sent(alpha))
        assertEquals(emptyList(), sent("http://alpha.example.org/".toHttpUrl()))
    }
}
