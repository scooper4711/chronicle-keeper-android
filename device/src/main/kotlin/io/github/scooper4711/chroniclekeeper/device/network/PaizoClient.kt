package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.OkHttpHttpClient
import io.github.scooper4711.tabletopkit.http.suiteUserAgent

/** The app's client: the kit's, naming itself to the sites as this app. */
object PaizoClient {
    /** A current Chrome on Android, with the generic device Chrome itself sends. */
    private const val CHROME = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/160.0.0.0 Mobile Safari/537.36"

    /** `bodyHosts` are the only hosts a form, and so the password, may go to; `isOnline` is asked after a failure. */
    fun make(version: String, bodyHosts: Set<String>, isOnline: () -> Boolean): HttpClient =
        OkHttpHttpClient(userAgent(version), bodyHosts, isOnline = isOnline)

    /**
     * Chrome's user agent, so paizo.com treats the app like a browser, then the app's name, version and website, so
     * the site can tell its requests apart. Never a device, an account or a person.
     */
    internal fun userAgent(version: String): String = "$CHROME ${suiteUserAgent("ChronicleKeeperAndroid", version)}"
}
