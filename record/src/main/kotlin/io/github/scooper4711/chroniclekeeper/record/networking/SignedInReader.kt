package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.parsing.SignInFormParser
import io.github.scooper4711.tabletopkit.accounts.Credentials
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
    /** What every reader of one client shares: where paizo.com is, the stored account, and the slow-answer watch. */
    class Settings(
        val endpoints: OrganizedPlayEndpoints,
        val storedAccount: () -> Credentials,
        val watch: SlowAnswerWatch,
        /** Runs the kept password's POST, and once more when its answer is lost. */
        val onceMore: suspend (suspend () -> String) -> String
    )

    private val endpoints get() = settings.endpoints

    fun expect(count: Int) {
        tally?.expect(count)
    }

    /** A page's HTML, signing in with the stored credentials first when paizo.com asks for them. */
    suspend fun signedInPage(url: String, operation: String): String {
        val response = get(url, operation)
        if (!SignInFormParser.isSignInPage(response.text)) return response.text
        expect(3)
        val reply = signIn()
        val retry = afterSignIn(reply) { get(url, operation) }
        SignInReply.check(reply = reply, accountPage = retry.text)
        return retry.text
    }

    /** A PDF, signing in first when paizo.com asks for it; null when the site answers with a page instead. */
    suspend fun signedInPDF(url: String, operation: String): ByteArray? {
        val response = get(url, operation)
        if (OrganizedPlayClient.isPDF(response.data)) return response.data
        if (!SignInFormParser.isSignInPage(response.text)) return null
        expect(3)
        val reply = signIn()
        val retry = afterSignIn(reply) { get(url, operation) }
        if (OrganizedPlayClient.isPDF(retry.data)) return retry.data
        SignInReply.check(reply = reply, accountPage = retry.text)
        return null
    }

    /**
     * The read after a sign-in. When paizo.com answered the sign-in with its form again, the password may have
     * been refused, and only this read can tell: if it fails, the step ends here, since trying it again would send
     * the password again (Maud's finding on #74).
     */
    private suspend fun <T> afterSignIn(reply: String, read: suspend () -> T): T =
        if (SignInFormParser.isSignInPage(reply)) endingTheStep(read) else read()

    private suspend fun <T> endingTheStep(body: suspend () -> T): T {
        try {
            return body()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw NotRetried(error)
        }
    }

    /**
     * Signs in with the kept password and returns paizo.com's answer. When the answer is lost twice the step ends:
     * paizo.com may have refused the password, and trying the step again would send it again.
     */
    private suspend fun signIn(): String {
        val request = signInRequest(settings.storedAccount())
        return endingTheStep { settings.onceMore { post(request) } }
    }

    /** Opens the sign-in page and fills in its form. */
    suspend fun signInRequest(account: Credentials): HttpRequest {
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
        return HttpRequest.postAjaxForm(url, form.fields(account))
    }

    /** Sends the filled-in sign-in form and returns paizo.com's answer. */
    suspend fun post(request: HttpRequest): String = answer(request).validated("Signing in").text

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
