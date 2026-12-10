package io.github.scooper4711.chroniclekeeper.record.catalog

import java.util.Locale

/**
 * The servers a cover may be loaded from: Paizo's and Warhorn's. Warhorn lists the address of each scenario's
 * cover as whoever entered it typed it, so an address elsewhere is left out rather than sending the player's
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

    private const val SCHEME = "https://"

    /** A host and perhaps a port, with nothing a second reader could take differently. */
    private val authorityPattern = Regex("^([A-Za-z0-9.-]+)(:[0-9]{1,5})?$")

    /** A step out of a folder, or one that stays in it, written plainly or with escapes: "/../", "/%2E./", "/.". */
    private val dotSegmentPattern = Regex("(^|/)(\\.|%2[eE]){1,2}(/|$)")

    /**
     * One of Warhorn's own S3 buckets, which imgix serves its uploads from: "warhorn-….s3.amazonaws.com" or
     * "warhorn-….s3.us-east-1.amazonaws.com".
     */
    private val warhornBucketPattern = Regex("^warhorn[a-z0-9.-]*\\.s3[a-z0-9.-]*\\.amazonaws\\.com$")

    /** Whether the app may load a cover from this address. */
    fun isAllowed(url: String): Boolean {
        if (!url.startsWith(SCHEME) || url.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return false
        val rest = url.substring(SCHEME.length)
        val authorityEnd = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
        val host = hostOf(rest.substring(0, authorityEnd)) ?: return false
        if (host == "paizo.com" || host.endsWith(".paizo.com")) return true
        // Paizo's store runs on BigCommerce, whose image server keeps each store's pictures under its own folder.
        if (host == "cdn11.bigcommerce.com") return isInPaizosFolder(pathOf(rest.substring(authorityEnd)))
        return host == "warhorn.imgix.net" || warhornBucketPattern.matches(host)
    }

    /** The host of an authority ("host:443"), in lower case, or null when it is anything but a host and a port. */
    private fun hostOf(authority: String): String? =
        authorityPattern.matchEntire(authority)?.groupValues?.get(1)?.lowercase(Locale.ROOT)

    private fun isInPaizosFolder(path: String): Boolean =
        path.startsWith("/$PAIZO_STORE/") && !dotSegmentPattern.containsMatchIn(path)

    private fun pathOf(afterAuthority: String): String = afterAuthority.substringBefore('?').substringBefore('#')
}
