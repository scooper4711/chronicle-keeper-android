package io.github.scooper4711.chroniclekeeper.device.network

import okhttp3.HttpUrl
import okhttp3.Request

/** What the server answered a request with: its status, its `Location` header, and the address it answered from. */
internal data class RedirectAnswer(val status: Int, val location: String?, val from: HttpUrl)

/**
 * Which redirects the client follows, instead of OkHttp. OkHttp sends a POST's body again on a 307 or a 308, wherever
 * it leads; the sign-in's body holds the password.
 *
 * - A redirect is never followed from `https` to `http`, and to `http` at all only where cleartext is allowed.
 * - A request that started with a body follows a redirect only to the same scheme, host and port as that request.
 *   A 301, 302 or 303 then sends no body, and a 307 or 308 sends it again, as OkHttp does.
 * - Any other request follows a redirect anywhere `https` leads.
 *
 * A redirect that isn't followed is the answer, as OkHttp does for an address it can't follow.
 */
internal class RedirectPolicy(private val allowsCleartext: Boolean) {
    /** The request that follows `current`'s answer, or null when it is not a redirect or isn't to be followed. */
    fun next(first: Request, current: Request, answer: RedirectAnswer): Request? {
        val (status, location, from) = answer
        if (status !in REDIRECTS || location == null) return null
        val target = from.resolve(location) ?: return null
        if (!isSchemeAllowed(from, target)) return null
        if (first.body != null && !isSameOrigin(first.url, target)) return null
        val builder = current.newBuilder().url(target)
        if (current.body != null && status !in KEEPING_THE_BODY) {
            builder.method("GET", null).removeHeader("Content-Type").removeHeader("Content-Length")
                .removeHeader("Transfer-Encoding")
        }
        return builder.build()
    }

    private fun isSchemeAllowed(from: HttpUrl, target: HttpUrl): Boolean =
        target.isHttps || (allowsCleartext && !from.isHttps)

    private fun isSameOrigin(first: HttpUrl, target: HttpUrl): Boolean =
        first.scheme == target.scheme && first.host == target.host && first.port == target.port

    private companion object {
        val REDIRECTS = setOf(300, 301, 302, 303, 307, 308)
        val KEEPING_THE_BODY = setOf(307, 308)
    }
}
