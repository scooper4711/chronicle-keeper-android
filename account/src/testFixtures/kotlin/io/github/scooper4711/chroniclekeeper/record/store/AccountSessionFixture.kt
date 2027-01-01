package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayClient
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.networking.RetryPolicy
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.tabletopkit.accounts.CredentialStore
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.accounts.InMemoryRefusalMark
import io.github.scooper4711.tabletopkit.accounts.KeptPassword
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html
import java.io.File

/** A made-up password, which no state, message or log of the session may show. */
const val SAMPLE_PASSWORD = "sample-password"

/**
 * paizo.com as the stub answers it: `acceptsSignIn` decides whether the account pages come back after signing in.
 * The fixtures' account has 9 characters, and a card whose PDF the stub hands over.
 */
fun accountStub(acceptsSignIn: Boolean = true): StubHttpClient {
    val stub = StubHttpClient()
    val summary = Fixture.text("summary")
    val signIn = Fixture.text("sign-in")
    val accountPage = if (acceptsSignIn) summary else signIn
    stub.on("myAccount/player") { html(accountPage) }
    stub.on("myAccount/allsessions") { html(Fixture.text("sessions-page1")) }
    stub.on("myAccount/rewards") { html(Fixture.text("boons")) }
    stub.on("/ajax/") { html(Fixture.text("sessions-page2-ajax")) }
    stub.on("DirectAction/signIn") { html(signIn) }
    stub.on("downloadOrgPlayCard") { HttpResponse("%PDF-1.4 a card".toByteArray()) }
    // A refused sign-in shows the form again; an accepted one answers with something else.
    val reply = if (acceptsSignIn) "<html></html>" else signIn
    stub.on("/ajax/", HttpMethod.Post) { html(reply) }
    return stub
}

/** Holds the first request whose address holds `fragment` until the gate opens; answers the rest at once. */
class HeldHttpClient(private val inner: HttpClient, private val fragment: String) : HttpClient {
    val gate = Gate()
    private var held = false

    /**
     * The same holding, also for a sign-in's own session: the clients these tests wrap keep no cookies, so their fresh
     * session is themselves. The forgetting is passed on.
     */
    override fun freshSession(): HttpClient =
        if (inner.freshSession() === inner) this else error("these tests wrap a cookieless client")

    override fun forgetSession() = inner.forgetSession()

    override suspend fun send(request: HttpRequest): HttpResponse {
        if (!held && fragment in request.url) {
            held = true
            gate.pass()
        }
        return inner.send(request)
    }
}

/** Counts the accounts saved. */
class CountingRepository(private val inner: CharacterRepository = InMemoryCharacterRepository()) :
    CharacterRepository by inner {
    var snapshotSaves = 0
        private set

    override fun saveSnapshot(snapshot: AccountSnapshot) {
        snapshotSaves += 1
        inner.saveSnapshot(snapshot)
    }
}

/** The parts of a session, for tests; the demo's drawings write a PDF's header and the text. */
// Six arguments, all but two with defaults: what the tests change of the live account.
fun liveAccount(
    http: HttpClient,
    folder: File,
    password: KeptPassword = keptPassword(),
    repository: CharacterRepository = InMemoryCharacterRepository(),
    progress: RefreshProgress? = null,
    retry: RetryPolicy = RetryPolicy.NONE
): AccountSession.LiveAccount = AccountSession.LiveAccount(
    client = OrganizedPlayClient(http, password, tally = progress, retry = retry),
    password = password,
    repository = repository,
    progress = progress,
    temporaryFolder = folder,
    drawBoon = { boon -> "%PDF-1.4 ${boon.name}".toByteArray() },
    drawPage = { text -> "%PDF-1.4 $text".toByteArray() },
    trimCard = { it }
)

/** A kept account over a store in memory, with nothing refused yet. */
fun keptPassword(credentials: CredentialStore = InMemoryCredentialStore()): KeptPassword =
    KeptPassword(credentials, InMemoryRefusalMark())
