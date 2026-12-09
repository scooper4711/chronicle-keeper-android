package io.github.scooper4711.chroniclekeeper.record.catalog

import java.util.Locale

/**
 * The servers a cover may be loaded from: Paizo's and Warhorn's. Warhorn lists the address of each scenario's
 * cover as whoever entered it typed it, so an address elsewhere is left out rather than sending the player's
 * internet address to a server the privacy policy doesn't name.
 *
 * An address is text here. It is read by hand rather than as a `java.net.URI`, which refuses a space, and it must
 * have `https://`, a host and no space or control character. The path is read as it is written, where Swift
 * decodes it first: an address that hides its store's folder behind percent escapes is therefore left out.
 */
object CoverHost {
    /** The folder of Paizo's store (store.paizo.com) on BigCommerce's image server. */
    internal const val PAIZO_STORE = "s-e0sdfpgiwh"

    private const val SCHEME = "https://"

    /**
     * One of Warhorn's own S3 buckets, which imgix serves its uploads from: "warhorn-….s3.amazonaws.com" or
     * "warhorn-….s3.us-east-1.amazonaws.com".
     */
    private val warhornBucketPattern = Regex("^warhorn[a-z0-9.-]*\\.s3[a-z0-9.-]*\\.amazonaws\\.com$")

    /** Whether the app may load a cover from this address. */
    fun isAllowed(url: String): Boolean {
        if (!url.startsWith(SCHEME) || url.any { it.isWhitespace() || it.isISOControl() }) return false
        val rest = url.substring(SCHEME.length)
        val authorityEnd = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
        val host = hostOf(rest.substring(0, authorityEnd)) ?: return false
        if (host == "paizo.com" || host.endsWith(".paizo.com")) return true
        // Paizo's store runs on BigCommerce, whose image server keeps each store's pictures under its own folder.
        if (host == "cdn11.bigcommerce.com") return pathOf(rest.substring(authorityEnd)).startsWith("/$PAIZO_STORE/")
        return host == "warhorn.imgix.net" || warhornBucketPattern.matches(host)
    }

    /** The host of an authority ("user@host:443"), in lower case, or null when it has none. */
    private fun hostOf(authority: String): String? {
        val host = authority.substringAfterLast('@').substringBefore(':').lowercase(Locale.ROOT)
        return host.ifEmpty { null }
    }

    private fun pathOf(afterAuthority: String): String = afterAuthority.substringBefore('?').substringBefore('#')
}
