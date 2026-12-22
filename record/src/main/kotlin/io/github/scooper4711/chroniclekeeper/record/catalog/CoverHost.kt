package io.github.scooper4711.chroniclekeeper.record.catalog

import java.util.Locale

/**
 * The servers a cover may be loaded from: Paizo's own, and the places Paizo keeps its pictures (its buckets at
 * Amazon and its store's image host). Warhorn keeps no covers of its own: each scenario's cover address is typed in
 * and points wherever the picture already is. So an address elsewhere is left out rather than sending the player's
 * internet address to a server the privacy policy doesn't name.
 *
 * An address is text here, read by hand rather than as a `java.net.URI`, which refuses a space. Whatever loads the
 * picture reads the same text with a reader of its own, and two readers can disagree about where the host ends
 * (a browser's reader takes a backslash for a slash, so "https://other.example\@paizo.com/" is at other.example
 * for it). So only the plainest form is allowed: `https://`, a host of ASCII letters, digits, dots and hyphens,
 * perhaps a port, and no login, backslash, space or control character anywhere. The path is read as it is written,
 * where Swift decodes it first, and a path that steps out of its folder ("..", also as "%2e") is refused.
 */
object CoverHost {
    /** The folder of Paizo's store (store.paizo.com) on BigCommerce's image server. */
    internal const val PAIZO_STORE = "s-e0sdfpgiwh"

    /** Paizo's bucket at Amazon, addressed by path on S3's regional host. */
    internal const val PAIZO_BUCKET = "paizo-images"

    /**
     * Paizo's two image buckets at Amazon, in both of S3's host styles. Exact names, never a pattern: anyone can
     * register a bucket whose name merely starts like these.
     */
    private val paizoBuckets = setOf(
        "paizo-images.s3-us-west-2.amazonaws.com", "paizo-images.s3.us-west-2.amazonaws.com",
        "paizo.s3-us-west-2.amazonaws.com", "paizo.s3.us-west-2.amazonaws.com"
    )

    /**
     * Hosts that serve many owners' pictures, each under its own first folder, with Paizo's folder on each: its
     * store on BigCommerce's image server, and its bucket addressed by path at Amazon.
     */
    private val paizoFolders = mapOf(
        "cdn11.bigcommerce.com" to PAIZO_STORE,
        "s3-us-west-2.amazonaws.com" to PAIZO_BUCKET
    )

    private const val SCHEME = "https://"

    /** A host and perhaps a port, with nothing a second reader could take differently. */
    private val authorityPattern = Regex("^([A-Za-z0-9.-]+)(:[0-9]{1,5})?$")

    /**
     * A step out of a folder, or one that stays in it, written plainly or with escapes: "/../", "/%2E./", "/.", and
     * with an escaped slash or backslash around it ("/..%2F"), which a server that decodes before it normalizes takes
     * for a separator.
     */
    private val dotSegmentPattern = Regex("(^|/|%2[fF]|%5[cC])(\\.|%2[eE]){1,2}(/|%2[fF]|%5[cC]|$)")

    /** Whether the app may load a cover from this address. */
    fun isAllowed(url: String): Boolean {
        if (!url.startsWith(SCHEME) || url.any(::isUnsafe)) return false
        val rest = url.substring(SCHEME.length)
        val authorityEnd = authorityEndOf(rest)
        val host = hostOf(rest.substring(0, authorityEnd)) ?: return false
        if (host == "paizo.com" || host.endsWith(".paizo.com") || host in paizoBuckets) return true
        val folder = paizoFolders[host] ?: return false
        return isInside(folder, pathOf(rest.substring(authorityEnd)))
    }

    /** A character a second reader of the address could take differently: white space, a control or a backslash. */
    private fun isUnsafe(character: Char): Boolean =
        character.isWhitespace() || character.isISOControl() || character == '\\'

    /** Where the authority ends in what follows the scheme: at the path, the query or the fragment. */
    private fun authorityEndOf(rest: String): Int =
        rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }

    /** The host of an authority ("host:443"), in lower case, or null when it is anything but a host and a port. */
    private fun hostOf(authority: String): String? =
        authorityPattern.matchEntire(authority)?.groupValues?.get(1)?.lowercase(Locale.ROOT)

    /** Whether the path starts in the folder and has no "." or ".." segment that could step out to another owner's. */
    private fun isInside(folder: String, path: String): Boolean =
        path.startsWith("/$folder/") && !dotSegmentPattern.containsMatchIn(path)

    private fun pathOf(afterAuthority: String): String = afterAuthority.substringBefore('?').substringBefore('#')
}
