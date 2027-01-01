package io.github.scooper4711.chroniclekeeper.record.networking

import java.util.Locale

/**
 * Whether an address is on the site the password may be sent to: `https`, and exactly the host of the base address.
 *
 * The sign-in form is Paizo's page, read from the network, and its action decides where the password goes. The
 * addresses are built on the base, but an action such as "https://other.example/x" or "//other.example/x" leads
 * off it, so the app checks the result before it sends anything (the owner's decision: the password goes only to
 * paizo.com).
 *
 * An address is read by hand, in the plainest form only, as `catalog/CoverHost` does: two readers can disagree about
 * where a host ends (a browser's reader takes a backslash for a slash). So `https://`, a host of ASCII letters,
 * digits, dots and hyphens, perhaps a port, and no login, backslash, space or control character anywhere. The
 * real client checks the host again, as its own library reads it.
 */
internal object PasswordDestination {
    private const val SCHEME = "https://"
    private const val DEFAULT_PORT = "443"

    private val authorityPattern = Regex("^([A-Za-z0-9.-]+)(?::([0-9]{1,5}))?$")

    /** True when `address` is `https` and has the same host (and port) as `base`. */
    fun isOnTheSiteOf(base: String, address: String): Boolean {
        val destination = originOf(address) ?: return false
        return destination == originOf(base)
    }

    /** The lower-case host and port of an address in the plainest form, or null for anything else. */
    private fun originOf(address: String): Pair<String, String>? {
        if (!address.startsWith(SCHEME)) return null
        if (address.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
        val rest = address.substring(SCHEME.length)
        val authorityEnd = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
        val match = authorityPattern.matchEntire(rest.substring(0, authorityEnd)) ?: return null
        val port = match.groupValues[2].ifEmpty { DEFAULT_PORT }.toInt().toString()
        return match.groupValues[1].lowercase(Locale.ROOT) to port
    }
}
