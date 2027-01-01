package io.github.scooper4711.chroniclekeeper.demiplane

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * A character's sheet on Demiplane, made only from a link that is one (`DemiplanePortraitSource.sheetURL` in the
 * Swift). `address` is built anew from the parts that were checked, so nothing else of the link is ever sent.
 */
class DemiplaneSheet private constructor(val address: String) {
    companion object {
        internal const val HOST = "app.demiplane.com"

        /** "nexus", the game, "character-sheet" and the sheet's id. */
        private const val PARTS = 4

        private val sheetId = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

        /** The sheet a link leads to, without its query and fragment; null when it is no Demiplane character sheet. */
        fun of(link: String): DemiplaneSheet? {
            val url = httpsUrlOn(HOST, link) ?: return null
            val parts = url.pathSegments.dropLastWhile(String::isEmpty)
            if (parts.size != PARTS || parts[0] != "nexus" || parts[2] != "character-sheet") return null
            if (parts[1].isEmpty() || !sheetId.matches(parts[3])) return null
            val address = HttpUrl.Builder().scheme("https").host(HOST)
            parts.forEach(address::addPathSegment)
            return DemiplaneSheet(address.build().toString())
        }
    }
}

/**
 * `address` as the client itself reads it, when it is an `https` one on exactly `host`: no other port, and no user name
 * in front of the host. Null for anything else.
 */
internal fun httpsUrlOn(host: String, address: String): HttpUrl? =
    address.toHttpUrlOrNull()?.takeIf {
        it.isHttps && it.host == host && it.port == HttpUrl.defaultPort("https") &&
            it.username.isEmpty() && it.password.isEmpty()
    }
