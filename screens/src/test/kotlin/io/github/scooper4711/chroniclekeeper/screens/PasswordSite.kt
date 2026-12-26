package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.store.accountStub
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.html
import java.net.SocketTimeoutException
import java.net.URLDecoder

/**
 * A made-up paizo.com that takes one right password and gives each session its own sign-in, as cookies do. It notes
 * every email and password it is sent.
 */
class PasswordSite(var right: String) {
    val emails = mutableListOf<String>()
    val passwords = mutableListOf<String>()

    /** The sign-in arrives, but its answer doesn't. */
    var losesAnswers = false

    private val pages = accountStub()
    private val working = Session()
    private val holding = HoldingHttpClient(accountStub(), "DirectAction/signIn")

    /** The app's client: the working session. */
    val http: HttpClient = working

    /** Ends the working session, so the next read asks for the password. */
    fun signOut() = working.forgetSession()

    /** Holds every sign-in page until `release`. */
    fun hold() = holding.hold()

    fun release() = holding.release()

    private fun answer(request: HttpRequest): Boolean {
        val fields = String(request.body ?: ByteArray(0), Charsets.UTF_8).split("&").associate { field ->
            URLDecoder.decode(field.substringBefore("="), "UTF-8") to
                URLDecoder.decode(field.substringAfter("="), "UTF-8")
        }
        // The names the saved sign-in page gives its two fields.
        emails += fields.getValue("e")
        passwords += fields.getValue("zzz")
        if (losesAnswers) throw SocketTimeoutException("timeout")
        return passwords.last() == right
    }

    private inner class Session : HttpClient {
        private var isSignedIn = false

        override fun freshSession(): HttpClient = Session()

        override fun forgetSession() {
            isSignedIn = false
        }

        override suspend fun send(request: HttpRequest): HttpResponse = when {
            "DirectAction/signIn" in request.url -> holding.send(request)
            request.method == HttpMethod.Post -> {
                isSignedIn = answer(request)
                html(if (isSignedIn) "<html></html>" else Fixture.text("sign-in-rejected-ajax"))
            }
            isSignedIn -> pages.send(request)
            else -> html(Fixture.text("sign-in"))
        }
    }
}
