package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.OkHttpHttpClient
import io.github.scooper4711.tabletopkit.http.suiteUserAgent

/**
 * The client that asks Demiplane for a portrait, apart from `PaizoClient`: it has cookies of its own, no host may be
 * sent a form or a password, and it names the app without a browser's name.
 */
object DemiplaneClient {
    /** `isOnline` is asked after a failure. */
    fun make(version: String, isOnline: () -> Boolean): HttpClient =
        OkHttpHttpClient(userAgent(version), bodyHosts = emptySet(), isOnline = isOnline)

    internal fun userAgent(version: String): String = suiteUserAgent("ChronicleKeeperAndroid", version)
}
