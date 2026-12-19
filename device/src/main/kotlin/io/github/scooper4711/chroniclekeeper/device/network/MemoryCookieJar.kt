package io.github.scooper4711.chroniclekeeper.device.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * paizo.com's session cookies, kept in memory only: nothing is written to disk, and they are gone when the app's
 * process is. The Swift's configuration does the same (`ephemeral`, cookies accepted, no cache).
 *
 * Cookies are kept in one list and offered to a request through OkHttp's own `Cookie.matches`, which compares the
 * cookie's domain, path and `Secure` flag with the request's address. So a cookie a host set for itself goes to that
 * host only, and a cookie set with a `Domain` goes to that domain's hosts, as a browser does. A cookie that a later
 * answer replaces (same name, domain and path) or that has expired is dropped.
 */
internal class MemoryCookieJar(private val clock: () -> Long = System::currentTimeMillis) : CookieJar {
    private val lock = Any()
    private val kept = mutableListOf<Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            for (cookie in cookies) {
                kept.removeAll { isSameCookie(it, cookie) }
                if (cookie.expiresAt > clock()) kept += cookie
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        val now = clock()
        kept.removeAll { it.expiresAt <= now }
        // Longer paths first, as RFC 6265 asks; the sort is stable, so the older cookie comes first among equals.
        kept.filter { it.matches(url) }.sortedByDescending { it.path.length }
    }

    /** Drops every cookie: the session is forgotten (#44). */
    fun clear() {
        synchronized(lock) { kept.clear() }
    }

    private fun isSameCookie(first: Cookie, second: Cookie): Boolean =
        first.name == second.name && first.domain == second.domain && first.path == second.path &&
            first.hostOnly == second.hostOnly
}
