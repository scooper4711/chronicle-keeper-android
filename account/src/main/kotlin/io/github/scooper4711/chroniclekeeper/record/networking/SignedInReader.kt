package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.parsing.SignInFormParser
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.KeptPassword
import io.github.scooper4711.tabletopkit.accounts.KeptPasswordError
import io.github.scooper4711.tabletopkit.accounts.SignInAnswer
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The requests of one kind of read, told to `tally` when it is given. The Swift passes `counted: Bool` along
 * instead; a reader with no tally is the uncounted one.
 */
internal class SignedInReader(
    private val tally: RequestTally?,
    private val client: HttpClient,
    private val settings: Settings
) {
    /** What every reader of one client shares: where paizo.com is, the kept password, and how it tries again. */
    class Settings(
        val endpoints: OrganizedPlayEndpoints,
        val password: KeptPassword,
        val watch: SlowAnswerWatch,
        /** Runs a read again as often as the client's policy says. */
        val reading: suspend (suspend () -> HttpResponse) -> HttpResponse,
        /** Runs the kept password's sign-in, and once more when its answer is lost. */
        val onceMore: suspend (suspend () -> Unit) -> Unit
    )

    private val endpoints get() = settings.endpoints

    fun expect(count: Int) {
        tally?.expect(count)
    }

    /** A page's HTML, signing in with the kept password first when paizo.com asks for it. */
    suspend fun signedInPage(url: String, operation: String): String {
        val response = get(url, operation)
        return if (SignInFormParser.isSignInPage(response.text)) signIn(url, operation).text else response.text
    }

    /** A PDF, signing in first when paizo.com asks for it; null when the site answers with a page instead. */
    suspend fun signedInPDF(url: String, operation: String): ByteArray? {
        val response = get(url, operation)
        val asksForPassword = !isPDF(response) && SignInFormParser.isSignInPage(response.text)
        return (if (asksForPassword) signIn(url, operation) else response).takeIf(::isPDF)?.data
    }

    /**
     * Signs in with the kept password and returns the page that asked for it. `KeptPassword` decides whether the
     * password may be sent, and is told what became of it. When the answer is lost it is sent at most once more, as
     * paizo.com may have refused it already; then the step ends, whatever retries it.
     */
    private suspend fun signIn(url: String, operation: String): HttpResponse {
        val password = settings.password
        if (password.email == null) throw OrganizedPlayError.NoCredentials()
        // Refused earlier: paizo.com isn't even asked for its sign-in page.
        if (password.isRefused) throw KeptPasswordError.Refused()
        expect(3)
        val form = signInForm()
        var page: HttpResponse? = null
        try {
            endingTheStep {
                settings.onceMore {
                    password.signIn { account ->
                        val (reply, read) = submit(form(account)) { get(url, operation) }
                        page = read
                        if (isPDF(read)) SignInAnswer.Accepted else SignInReply.answer(reply, read.text)
                    }
                }
            }
        } catch (ended: NotRetried) {
            // The user signed in anew meanwhile: the old account's session goes, and the step goes on as the new one.
            if (ended.failure !is KeptPasswordError.AccountChanged) throw OrganizedPlayError.ofKeptPassword(ended)
            client.forgetSession()
            return signIn(url, operation)
        }
        // Without a page, another request signed in while this one waited for it.
        return page ?: get(url, operation)
    }

    /**
     * Submits the filled-in form once, then reads a page that shows whether paizo.com took it. Only the reading is
     * tried again, and its failure ends the sign-in: trying that again would send the password again (Maud's finding
     * on #74).
     */
    suspend fun submit(request: HttpRequest, read: suspend () -> HttpResponse): Pair<String, HttpResponse> {
        val reply = answer(request).validated("Signing in").text
        return Pair(reply, endingTheStep { settings.reading(read) })
    }

    private fun isPDF(response: HttpResponse) = OrganizedPlayClient.isPDF(response.data)

    private suspend fun <T> endingTheStep(body: suspend () -> T): T {
        try {
            return body()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw NotRetried(error)
        }
    }

    /** Opens the sign-in page, and returns what fills in its form. */
    suspend fun signInForm(): (Credentials) -> HttpRequest {
        val page = get(endpoints.signInPage, "Opening the sign-in page")
        SignInReply.checkSupported(page.text)
        // No password field at all is an error or maintenance page, sent with an OK status during an outage.
        if (!SignInFormParser.isSignInPage(page.text)) throw OrganizedPlayError.SignInPageMissing()
        val form = SignInFormParser.form(page.text)
        val url = endpoints.ajaxUpdate(form.ajaxActionPath, form.containerID)
        // The form is Paizo's page, and its action can name another site: the password goes only to paizo.com.
        if (!PasswordDestination.isOnTheSiteOf(endpoints.base, url)) {
            throw OrganizedPlayError.SignInChanged("paizo.com now signs in on another site")
        }
        return { account -> HttpRequest.postAjaxForm(url, form.fields(account)) }
    }

    suspend fun get(url: String, operation: String): HttpResponse =
        answer(HttpRequest(url)).validated(operation)

    suspend fun ajaxGet(url: String, operation: String): HttpResponse =
        answer(HttpRequest.ajaxGet(url)).validated(operation)

    /**
     * paizo.com's answer, counted for the progress bar whatever its status. An answer that takes longer than
     * `slowAnswer` is noted in the status bar while it is awaited.
     */
    private suspend fun answer(request: HttpRequest): HttpResponse {
        val response = settings.watch.around { client.send(request) }
        tally?.received()
        return response
    }
}

/**
 * `send`, watched by a coroutine beside it that notes a slow answer once `slowAnswer` has passed. The watch is
 * stopped when the answer comes, or the call fails or is canceled, and its note, if it gave one, is taken back:
 * the Swift's `settle`, which runs whatever happens, so it runs here outside the cancellation.
 */
internal class SlowAnswerWatch(private val notes: RequestTally?, private val slowAnswer: Duration) {
    suspend fun <T> around(send: suspend () -> T): T = coroutineScope {
        val noted = AtomicBoolean(false)
        val watch = launch {
            delay(slowAnswer)
            notes?.note(CallNote.SLOW)
            noted.set(true)
        }
        try {
            send()
        } finally {
            withContext(NonCancellable) {
                watch.cancelAndJoin()
                if (noted.get()) notes?.note(null)
            }
        }
    }
}

/** A failure that ends its step without a retry, which the client's `retrying` passes on as `failure` itself. */
internal class NotRetried(val failure: Exception) : Exception(failure)
