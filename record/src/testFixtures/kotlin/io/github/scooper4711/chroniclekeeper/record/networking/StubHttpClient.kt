package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.tabletopkit.accounts.Credentials

/** Answers requests from a list of rules, in order, and records what was asked. It never reaches a real site. */
class StubHttpClient : HttpClient {
    private class Rule(val matches: (HttpRequest) -> Boolean, val respond: () -> HttpResponse)

    private val lock = Any()
    private val rules = mutableListOf<Rule>()
    private val requests = mutableListOf<HttpRequest>()

    /** Answers a request whose address holds `fragment`; a later rule wins over an earlier one. */
    fun on(fragment: String, method: HttpMethod = HttpMethod.Get, respond: () -> HttpResponse) {
        synchronized(lock) { rules += Rule({ fragment in it.url && it.method == method }, respond) }
    }

    override suspend fun send(request: HttpRequest): HttpResponse {
        val rule = synchronized(lock) {
            requests += request
            rules.lastOrNull { it.matches(request) }
        }
        return rule?.respond?.invoke() ?: HttpResponse(ByteArray(0), statusCode = 404)
    }

    val sentRequests: List<HttpRequest>
        get() = synchronized(lock) { requests.toList() }

    /** What `freshSession` gives when a test sets it: a site of its own, such as one where nobody is signed in. */
    var fresh: StubHttpClient? = null

    /** How many times the session was forgotten. */
    var forgotten = 0
        private set

    override fun freshSession(): HttpClient = fresh ?: this

    override fun forgetSession() {
        synchronized(lock) { forgotten += 1 }
    }
}

/** An answer of HTML text with an OK status. */
fun html(text: String): HttpResponse = HttpResponse(text.toByteArray(Charsets.UTF_8))

/** A made-up account. */
val sampleAccount = Credentials(email = "player@example.com", password = "s3cret pass&")

/**
 * paizo.com with the fixtures' account (77 sessions on 2 pages, 5 boons), signed in: every page answers as it does
 * for a signed-in user, the sign-in page shows its form, and a submitted form gets an empty page.
 */
fun signedInStub(): StubHttpClient {
    val stub = StubHttpClient()
    val summary = Fixture.text("summary")
    val page1 = Fixture.text("sessions-page1")
    val page2 = Fixture.text("sessions-page2-ajax")
    val signIn = Fixture.text("sign-in")
    val boons = Fixture.text("boons")
    stub.on("myAccount/player") { html(summary) }
    stub.on("myAccount/allsessions") { html(page1) }
    stub.on("myAccount/rewards") { html(boons) }
    stub.on("/ajax/") { html(page2) }
    stub.on("DirectAction/signIn") { html(signIn) }
    stub.on("/ajax/", HttpMethod.Post) { html("<html></html>") }
    return stub
}

/** The query of an address given as text, or null when it has none. */
fun queryOf(url: String): String? = if ("?" in url) url.substringAfter("?").substringBefore("#") else null

/** The path of an address given as text. */
fun pathOf(url: String): String = url.substringAfter("://").let { rest ->
    "/" + rest.substringAfter("/", "").substringBefore("?").substringBefore("#")
}
