package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.HttpClient
import java.net.InetAddress
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.Protocol

/**
 * Servers on this machine for the client's tests, and the names they answer to. Every name is looked up as this
 * machine, so no test asks the network's name service or reaches a real site; `alpha.example.org` and the others are
 * only names a request carries.
 */
internal class LocalSites : AutoCloseable {
    private val servers = mutableListOf<MockWebServer>()

    /** A name that stands for this machine, whatever it is. */
    val dns = Dns { listOf(InetAddress.getByName("localhost")) }

    fun start(prepare: (MockWebServer) -> Unit = {}): MockWebServer = MockWebServer().also {
        prepare(it)
        it.start()
        servers += it
    }

    /** An `http` address of `server` under `name`. */
    fun address(server: MockWebServer, path: String = "/", name: String = ALPHA): String =
        "http://$name:${server.port}$path"

    /** A client that may go to local servers over `http` and sends bodies to `bodyHosts` only. */
    fun client(
        bodyHosts: Set<String> = setOf(ALPHA),
        isOnline: () -> Boolean = { true },
        settings: ClientSettings = settings()
    ): HttpClient = OkHttpHttpClient("1.0", bodyHosts, isOnline, settings)

    fun settings(
        callTimeoutMillis: Long = 10_000,
        readTimeoutMillis: Long = 10_000,
        idleTimeMillis: Long = 5_000,
        protocols: List<Protocol>? = null,
        listener: EventListener = EventListener.NONE
    ) = ClientSettings(
        callTimeout = java.time.Duration.ofMillis(callTimeoutMillis),
        readTimeout = java.time.Duration.ofMillis(readTimeoutMillis),
        idleTime = java.time.Duration.ofMillis(idleTimeMillis),
        dns = dns,
        allowsCleartext = true,
        protocols = protocols,
        listener = listener
    )

    override fun close() = servers.forEach { it.close() }

    companion object {
        const val ALPHA = "alpha.example.org"
        const val BETA = "beta.example.org"
        const val GAMMA = "gamma.example.org"
    }
}

/** A made-up password that no test may ever see in a message. */
internal const val SAMPLE_PASSWORD = "sample-password"

internal fun answer(body: String = "", code: Int = 200): MockResponse =
    MockResponse.Builder().code(code).body(body).build()

/** A cookie the way a server sends it. */
internal fun cookieAnswer(cookie: String): MockResponse =
    MockResponse.Builder().addHeader("Set-Cookie", cookie).body("ok").build()

internal fun redirect(code: Int, to: String): MockResponse =
    MockResponse.Builder().code(code).addHeader("Location", to).build()
