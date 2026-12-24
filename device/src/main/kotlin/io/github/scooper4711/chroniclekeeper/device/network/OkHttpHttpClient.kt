package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.HttpClient
import io.github.scooper4711.chroniclekeeper.record.networking.HttpMethod
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import io.github.scooper4711.chroniclekeeper.record.networking.HttpResponse
import java.io.IOException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * `HttpClient` on OkHttp: the Swift's `URLSessionHTTPClient`. Cookies live in memory only, nothing is cached, a server
 * that says nothing for 30 seconds has timed out, and every request names the app.
 *
 * **The password goes only where `bodyHosts` says.** A request with a body (the sign-in form is one) is refused,
 * before anything is sent, when its host, as OkHttp reads the address, isn't in `bodyHosts`. OkHttp's own redirect
 * following is off: a request with a body follows a redirect only to the same scheme, host and port, and a
 * redirect from `https` to `http` is never followed. Nothing is logged, and no message of the library is passed on,
 * since it can hold the address.
 *
 * **A request goes out once for each `send`,** redirects aside. OkHttp would send some again by itself, at once and
 * without a word, so the app's count of its tries and the waits between them (`RetryPolicy`) would not be what the
 * site sees. Without that, a kept connection the site has closed meanwhile is a failure, so an idle one is let go
 * after a few seconds.
 *
 * `isOnline` says whether the system has a network. Android reports "no such host" when it is offline, and only the
 * system can tell the two apart; the class needs no `Context` that way, so its tests run on the JVM.
 */
class OkHttpHttpClient internal constructor(
    private val version: String,
    private val allowedBodyHosts: Set<String>,
    private val isOnline: () -> Boolean,
    private val settings: ClientSettings
) : HttpClient {
    /** The client for the app: `https` only, with the system's own network. */
    constructor(version: String, bodyHosts: Set<String>, isOnline: () -> Boolean = { true }) :
        this(version, bodyHosts, isOnline, ClientSettings())

    private val userAgent = userAgent(version)
    private val bodyHosts = allowedBodyHosts.map { it.lowercase(Locale.ROOT) }.toSet()
    private val cookies = MemoryCookieJar()
    private val client = makeClient(settings, cookies)

    /** A client with the same settings and a cookie jar of its own (the Swift's new ephemeral session). */
    override fun freshSession(): HttpClient = OkHttpHttpClient(version, allowedBodyHosts, isOnline, settings)

    override fun forgetSession() = cookies.clear()

    override suspend fun send(request: HttpRequest): HttpResponse {
        val first = prepared(request)
        try {
            return follow(first)
        } catch (failure: IOException) {
            throw connectionError(failure)
        }
    }

    /** The request as OkHttp sends it, or a refusal before anything is sent. */
    private fun prepared(request: HttpRequest): Request {
        val url = request.url.toHttpUrlOrNull() ?: throw ConnectionError(ConnectionError.Code.BadUrl)
        if (!url.isHttps && !settings.allowsCleartext) throw ConnectionError(ConnectionError.Code.BadUrl)
        val hasBody = request.method == HttpMethod.Post || request.body != null
        if (hasBody && url.host !in bodyHosts) throw ConnectionError(ConnectionError.Code.BadUrl)
        return try {
            build(url, request)
        } catch (failure: IllegalArgumentException) {
            // OkHttp's message can hold the header's value or the address: it is not passed on.
            throw ConnectionError(ConnectionError.Code.Other)
        }
    }

    private fun build(url: HttpUrl, request: HttpRequest): Request {
        val builder = Request.Builder().url(url)
        val body = request.body
        for ((name, value) in request.headers) {
            // The body's own type sets Content-Type; the app's name is ours to set, whatever the caller says.
            if (!name.equals("Content-Type", ignoreCase = true) && !name.equals("User-Agent", ignoreCase = true)) {
                builder.header(name, value)
            }
        }
        builder.header("User-Agent", userAgent)
        when (request.method) {
            HttpMethod.Get -> {
                require(body == null) { "A GET has no body" }
                builder.get()
            }
            HttpMethod.Post -> {
                val type = request.header("Content-Type")?.toMediaTypeOrNull()
                builder.post((body ?: ByteArray(0)).toRequestBody(type))
            }
        }
        return builder.build()
    }

    private suspend fun follow(first: Request): HttpResponse {
        var request = first
        var redirects = 0
        val policy = RedirectPolicy(settings.allowsCleartext)
        while (true) {
            val answer = answer(request)
            val next = policy.next(first, request, RedirectAnswer(answer.status, answer.location, answer.url))
            if (next == null) return HttpResponse(answer.data, answer.status, answer.url.toString())
            if (++redirects > MAXIMUM_REDIRECTS) throw ConnectionError(ConnectionError.Code.Other)
            request = next
        }
    }

    /**
     * One call, read whole on OkHttp's thread. A canceled coroutine cancels the call. A call that ends on its
     * timeout is canceled by OkHttp too, so `isCanceled` can't tell the two apart: the coroutine's own state does
     * (an answer for a canceled coroutine is dropped, and the coroutine ends with a `CancellationException`).
     */
    private suspend fun answer(request: Request): Answer = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                try {
                    continuation.resume(response.use(::read))
                } catch (failure: IOException) {
                    continuation.resumeWithException(failure)
                } catch (failure: Exception) {
                    // Whatever else reading the answer throws is a failed request too: left alone it would never
                    // end the wait, and its text, which is the library's, is not passed on.
                    continuation.resumeWithException(ConnectionError(ConnectionError.Code.Other))
                }
            }
        })
    }

    private fun read(response: Response): Answer = Answer(
        status = response.code,
        location = response.header("Location"),
        url = response.request.url,
        data = response.body.bytes()
    )

    private fun connectionError(failure: IOException): ConnectionError = when {
        failure is ConnectionError -> failure
        // The server closed the connection before the whole answer came. OkHttp's text holds the address.
        failure.message?.startsWith("unexpected end of stream") == true ->
            ConnectionError(ConnectionError.Code.CannotConnectToHost)
        failure is UnknownHostException && !isOnline() -> ConnectionError(ConnectionError.Code.NotConnectedToInternet)
        else -> lostUnlessNamed(ConnectionError.from(failure))
    }

    /**
     * OkHttp says that an HTTP/2 connection is gone in several ways, some of them with a bare `IOException`: a request
     * it couldn't finish for no reason of its own is a lost connection, which the app may try again.
     */
    private fun lostUnlessNamed(error: ConnectionError): ConnectionError =
        if (error.code == ConnectionError.Code.Other) ConnectionError(ConnectionError.Code.NetworkConnectionLost)
        else error

    private class Answer(val status: Int, val location: String?, val url: HttpUrl, val data: ByteArray)

    companion object {
        /** The most redirects one request follows, as OkHttp's own limit. */
        private const val MAXIMUM_REDIRECTS = 20

        /** The most connections kept open for a next request, as OkHttp's own. */
        private const val IDLE_CONNECTIONS = 5

        /** A current Chrome on Android, with the generic device Chrome itself sends. */
        private const val CHROME = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/160.0.0.0 Mobile Safari/537.36"

        /**
         * Chrome's user agent, so paizo.com treats the app like a browser, then the app's name, version and website,
         * so the site can tell its requests apart. Never a device, an account or a person.
         */
        internal fun userAgent(version: String): String =
            "$CHROME ChronicleKeeperAndroid/$version (Tableside Toolkit; +https://www.tablesidetoolkit.com)"

        private fun makeClient(settings: ClientSettings, jar: MemoryCookieJar): OkHttpClient = OkHttpClient.Builder()
            .cookieJar(jar)
            .cache(null)
            .followRedirects(false)
            .followSslRedirects(false)
            .callTimeout(settings.callTimeout)
            .connectTimeout(settings.connectTimeout)
            .readTimeout(settings.readTimeout)
            .dns(settings.dns)
            .eventListener(settings.listener)
            .retryOnConnectionFailure(false)
            .addNetworkInterceptor(NoRetryAfter)
            .connectionPool(ConnectionPool(IDLE_CONNECTIONS, settings.idleTime.toMillis(), TimeUnit.MILLISECONDS))
            .connectionSpecs(
                if (settings.allowsCleartext) listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.CLEARTEXT)
                else listOf(ConnectionSpec.MODERN_TLS)
            )
            .apply { settings.protocols?.let(::protocols) }
            .build()
    }
}
