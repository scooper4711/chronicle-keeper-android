package io.github.scooper4711.chroniclekeeper.record.networking

import java.net.URI
import java.net.URISyntaxException
import java.time.Instant

/** The paizo.com addresses the app uses, as text. */
class OrganizedPlayEndpoints(val base: String = "https://paizo.com") {
    private val origin: String
    private val basePath: String

    init {
        val address = try {
            URI(base)
        } catch (failure: URISyntaxException) {
            throw IllegalArgumentException("Making the paizo.com addresses: the base is not an address", failure)
        }
        require(address.scheme != null && address.rawAuthority != null) {
            "Making the paizo.com addresses: the base has no scheme or host"
        }
        origin = "${address.scheme}://${address.rawAuthority}"
        basePath = address.rawPath.orEmpty()
    }

    val signInPage: String
        get() = url("/cgi-bin/WebObjects/Store.woa/wa/DirectAction/signIn?path=organizedplay/myAccount")

    val summaryPage: String
        get() = url("/cgi-bin/WebObjects/Store.woa/wa/browse?path=organizedPlay/myAccount/player")

    val sessionsPage: String
        get() = url("/cgi-bin/WebObjects/Store.woa/wa/browse?path=organizedPlay/myAccount/allsessions")

    /** The Boons tab ("rewards" in the address). */
    val boonsPage: String
        get() = url("/cgi-bin/WebObjects/Store.woa/wa/browse?path=organizedPlay/myAccount/rewards")

    /**
     * An Ajax update: the component URL with the update container and a cache-busting timestamp, as the site's own
     * script sends it. Three arguments, as the Swift has them: the third is only ever given by tests.
     */
    fun ajaxUpdate(path: String, containerID: String, timestamp: Instant = Instant.now()): String {
        val separator = if ("?" in path) "&" else "?"
        return url("$path${separator}_u=$containerID&${timestamp.toEpochMilli()}")
    }

    /**
     * `pathAndQuery` read against the base, as Foundation's `URL(string:relativeTo:)` does, but on text: the page's
     * own characters stay as they are (a raw space stays a space) for the real client to encode. `java.net.URI`
     * refuses such text, which is why this is done by hand (RFC 3986, section 5.2).
     */
    internal fun url(pathAndQuery: String): String = when {
        SCHEME.containsMatchIn(pathAndQuery) -> pathAndQuery
        pathAndQuery.startsWith("//") -> origin.substringBefore("//") + pathAndQuery
        pathAndQuery.startsWith("/") -> origin + withoutDotSegments(pathAndQuery)
        pathAndQuery.isEmpty() || pathAndQuery.startsWith("?") || pathAndQuery.startsWith("#") ->
            origin + basePath + pathAndQuery
        else -> origin + withoutDotSegments(basePath.substringBeforeLast("/", "") + "/" + pathAndQuery)
    }

    private companion object {
        val SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

        /** The path with its "." and ".." steps taken, and the query or fragment after it as it is. */
        fun withoutDotSegments(pathAndRest: String): String {
            val restAt = pathAndRest.indexOfAny(charArrayOf('?', '#')).let { if (it < 0) pathAndRest.length else it }
            val steps = ArrayDeque<String>()
            val parts = pathAndRest.substring(0, restAt).split("/").drop(1)
            parts.forEachIndexed { index, part ->
                val isLast = index == parts.lastIndex
                when (part) {
                    "." -> if (isLast) steps.addLast("")
                    ".." -> {
                        steps.removeLastOrNull()
                        if (isLast) steps.addLast("")
                    }
                    else -> steps.addLast(part)
                }
            }
            return "/" + steps.joinToString("/") + pathAndRest.substring(restAt)
        }
    }
}
