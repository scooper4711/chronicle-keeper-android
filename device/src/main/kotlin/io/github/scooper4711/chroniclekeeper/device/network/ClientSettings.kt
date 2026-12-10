package io.github.scooper4711.chroniclekeeper.device.network

import java.time.Duration
import okhttp3.Dns
import okhttp3.EventListener

/**
 * What the tests change about the client: short timeouts, a name lookup of their own and plain `http` to a server on
 * this machine. It is `internal`, so no other module can make one: the app's client has the defaults, which allow
 * only `https`.
 */
internal class ClientSettings(
    /** The whole call, as the Swift's 60 seconds. */
    val callTimeout: Duration = Duration.ofSeconds(60),
    val connectTimeout: Duration = Duration.ofSeconds(20),
    val readTimeout: Duration = Duration.ofSeconds(30),
    val dns: Dns = Dns.SYSTEM,
    val allowsCleartext: Boolean = false,
    /** Told of each call's events, so a test can see that a canceled coroutine canceled its call. */
    val listener: EventListener = EventListener.NONE
)
