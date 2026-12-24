package io.github.scooper4711.chroniclekeeper.device.network

import java.time.Duration
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.Protocol

/**
 * What the tests change about the client: short timeouts, a name lookup of their own and plain `http` to a server on
 * this machine. It is `internal`, so no other module can make one: the app's client has the defaults, which allow
 * only `https`.
 */
internal class ClientSettings(
    /**
     * How long the server may say nothing, while connected: the Swift's 30 seconds (`timeoutIntervalForRequest`,
     * 60 until #158), which start again whenever bytes arrive. A retry follows a timeout, so a stuck call doesn't
     * hold the refresh up for long. The connect and call timeouts have no counterpart in that change and stay.
     */
    val readTimeout: Duration = Duration.ofSeconds(30),
    val connectTimeout: Duration = Duration.ofSeconds(20),
    /**
     * The whole call, answer included. The Swift sets no such limit (URLSession's own is a week); this one only
     * ends an answer that trickles without end, and is long enough for a large PDF on a slow network.
     */
    val callTimeout: Duration = Duration.ofMinutes(5),
    /**
     * How long a connection is kept open with nothing to do. Short, since a site closes an idle one without telling:
     * long enough for the pages of one refresh, which follow each other within a second or two.
     */
    val idleTime: Duration = Duration.ofSeconds(5),
    val dns: Dns = Dns.SYSTEM,
    val allowsCleartext: Boolean = false,
    /** What the client may speak; null for OkHttp's own choice, HTTP/2 where the site has it, as paizo.com does. */
    val protocols: List<Protocol>? = null,
    /** Told of each call's events, so a test can see that a canceled coroutine canceled its call. */
    val listener: EventListener = EventListener.NONE
)
