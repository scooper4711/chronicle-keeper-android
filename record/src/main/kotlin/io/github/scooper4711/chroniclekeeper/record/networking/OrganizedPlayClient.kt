package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardSource
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalogSource
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.parsing.BoonsPageParser
import io.github.scooper4711.chroniclekeeper.record.parsing.PageRange
import io.github.scooper4711.chroniclekeeper.record.parsing.RewardListParser
import io.github.scooper4711.chroniclekeeper.record.parsing.SessionsPage
import io.github.scooper4711.chroniclekeeper.record.parsing.SessionsPageParser
import io.github.scooper4711.chroniclekeeper.record.parsing.SignInFormParser
import io.github.scooper4711.chroniclekeeper.record.parsing.SummaryPageParser
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Signs in to paizo.com and reads the player's characters, sessions and boons, and the lists of free rewards. It only
 * ever reads.
 *
 * The Swift's is an actor, but it holds nothing that changes, so a plain class does the same here; the requests go
 * one at a time because the `HttpClient` it is given is a `PacedHttpClient`. Six arguments, as the Swift has them:
 * the last four have defaults and are given by name.
 */
class OrganizedPlayClient(
    private val http: HttpClient,
    private val credentials: CredentialStore,
    private val endpoints: OrganizedPlayEndpoints = OrganizedPlayEndpoints(),
    /** Told of each request coming and each answer, for a refresh's progress bar (R1.18). */
    tally: RequestTally? = null,
    /** How a step is tried again when paizo.com stumbles (R9.8); the app passes `RetryPolicy.PAIZO`. */
    private val retry: RetryPolicy = RetryPolicy.NONE,
    /** How long an answer may take before the status bar says paizo.com is slow (#158). */
    private val slowAnswer: Duration = 5.seconds
) : BoonSource, RewardCatalogSource, OrganizedPlayCardSource {
    /**
     * Told what the calls wait on, for counted and uncounted reads alike: the Swift notes to its one `tally`, and a
     * boon's download is noted too.
     */
    private val notes = tally

    /** Reads whose requests the refresh's progress bar counts. */
    private val counted = Reader(tally, http)

    /** Reads with their own count, which the refresh's bar leaves out: the boon PDFs (R1.7). */
    private val uncounted = Reader(null, http)

    /**
     * Signs in with new credentials and keeps them only when paizo.com accepts them. Each request is its own step, so
     * a password paizo.com answered is never sent again (Maud's finding on #74). The POST is tried again at most once,
     * with the same form, for an answer lost on the way: paizo.com may have refused it, and a new sign-in page in a
     * session it accepted may have no password field (chronicle-keeper#196).
     */
    suspend fun signIn(account: Credentials) {
        // A session of its own (#44): a session already signed in can't make a wrong password look right, and a
        // failed check can't leave the working session on another account. Once kept, the working session is dropped.
        val checking = Reader(notes, http.freshSession())
        checking.expect(3)
        val request = retrying { checking.signInRequest(account) }
        val reply = retrying(retry.limited(to = 1)) { checking.post(request) }
        val check = retrying { checking.get(endpoints.summaryPage, "Checking the sign-in") }
        SignInReply.check(reply = reply, accountPage = check.text)
        credentials.save(account)
        http.forgetSession()
    }

    /** Drops paizo.com's session, after the password was forgotten (#44). */
    fun signOut() = http.forgetSession()

    suspend fun fetchAccount(): AccountSnapshot {
        // The Summary tab, the Sessions tab's first page and the Boons tab; more pages and a sign-in as they come.
        counted.expect(3)
        val (characters, card) = retrying {
            val summary = counted.signedInPage(endpoints.summaryPage, "Reading the Summary tab")
            Pair(SummaryPageParser.characters(summary), SummaryPageParser.cardLink(summary, endpoints.base))
        }
        // The Sessions tab's pages chain, so a failure anywhere reads them again from the first.
        val sessions = retrying { allSessions() }
        val boons = retrying {
            val boonsPage = counted.signedInPage(endpoints.boonsPage, "Reading the Boons tab")
            BoonsPageParser.boons(boonsPage, endpoints.base)
        }
        return AccountSnapshot(
            characters = characters,
            sessions = sessions,
            boons = boons,
            fetchedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS),
            card = card
        )
    }

    /**
     * Downloads a boon's PDF, signing in first when paizo.com asks for it.
     * Boons download after the refresh, with their own count (R1.7), so the refresh's bar doesn't count them.
     */
    override suspend fun pdf(boon: Boon): ByteArray? = retrying {
        uncounted.signedInPDF(boon.downloadURL, "Downloading the boon ${boon.name}")
    }

    /** Downloads the player's Organized Play ID card, signing in first when paizo.com asks for it. */
    override suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray? {
        counted.expect(1)
        return retrying { counted.signedInPDF(link.downloadURL, "Downloading your ${link.title} card") }
    }

    /**
     * Opens each list of free rewards on the Boons tab, as the page's own "click to expand" does, and reads it.
     * Nothing is chosen or bought: each is a request for the list.
     */
    override suspend fun rewardCatalog(): RewardCatalog {
        counted.expect(1)
        val lists = retrying {
            val page = counted.signedInPage(endpoints.boonsPage, "Reading the Boons tab")
            RewardListParser.links(page)
        }
        val offers = mutableListOf<RewardOffer>()
        counted.expect(lists.size)
        for (list in lists) {
            val url = endpoints.ajaxUpdate(list.link.path, list.link.containerID)
            offers += retrying {
                val response = counted.ajaxGet(url, "Reading the list of ${list.title}")
                RewardListParser.offers(response.text, list.title)
            }
        }
        return RewardCatalog(offers, Instant.now().truncatedTo(ChronoUnit.SECONDS))
    }

    private suspend fun allSessions(): List<PlayedSession> {
        val first = counted.signedInPage(endpoints.sessionsPage, "Reading the Sessions tab")
        var page = SessionsPageParser.page(first)
        val sessions = page.sessions.toMutableList()
        var cardGameRows = page.cardGameRows
        val expectedTotal = page.range?.total
        var pagesRead = 1
        var pagesExpected = 1 + pagesAfter(page.range, MAXIMUM_PAGES - 1)
        counted.expect(pagesExpected - 1)
        while (true) {
            val next = nextPage(page, pagesRead) ?: break
            if (pagesRead >= pagesExpected) {
                pagesExpected += 1
                counted.expect(1)
            }
            val url = endpoints.ajaxUpdate(next.path, next.containerID)
            val response = counted.ajaxGet(url, "Reading page ${pagesRead + 1} of the Sessions tab")
            page = SessionsPageParser.page(response.text)
            sessions += page.sessions
            cardGameRows += page.cardGameRows
            pagesRead += 1
        }
        // The total counts the Adventure Card Society's sessions too, which the app leaves out (Stephen, 2026-12-19: "We don't support those").
        checkComplete(sessions.size + cardGameRows, expectedTotal)
        return sessions
    }

    /** The page's "next" link while there is one, its range says more follow, and the guard allows another. */
    private fun nextPage(page: SessionsPage, pagesRead: Int) =
        page.nextPage?.takeIf { page.range?.isLastPage == false && pagesRead < MAXIMUM_PAGES }

    private fun checkComplete(rowsRead: Int, total: Int?) {
        if (total == null || rowsRead == total) return
        throw OrganizedPlayError.IncompletePaging(read = rowsRead, total = total)
    }

    private fun storedAccount(): Credentials {
        val account = credentials.load()
        if (account != null && account.isComplete) return account
        throw OrganizedPlayError.NoCredentials()
    }

    /**
     * The requests of one kind of read, told to `tally` when it is given. The Swift passes `counted: Bool` along
     * instead; a reader with no tally is the uncounted one.
     */
    private inner class Reader(private val tally: RequestTally?, private val client: HttpClient) {
        fun expect(count: Int) {
            tally?.expect(count)
        }

        /** A page's HTML, signing in with the stored credentials first when paizo.com asks for them. */
        suspend fun signedInPage(url: String, operation: String): String {
            val response = get(url, operation)
            if (!SignInFormParser.isSignInPage(response.text)) return response.text
            expect(3)
            val reply = submitSignIn(storedAccount())
            val retry = afterSignIn(reply) { get(url, operation) }
            SignInReply.check(reply = reply, accountPage = retry.text)
            return retry.text
        }

        /** A PDF, signing in first when paizo.com asks for it; null when the site answers with a page instead. */
        suspend fun signedInPDF(url: String, operation: String): ByteArray? {
            val response = get(url, operation)
            if (isPDF(response.data)) return response.data
            if (!SignInFormParser.isSignInPage(response.text)) return null
            expect(3)
            val reply = submitSignIn(storedAccount())
            val retry = afterSignIn(reply) { get(url, operation) }
            if (isPDF(retry.data)) return retry.data
            SignInReply.check(reply = reply, accountPage = retry.text)
            return null
        }

        /**
         * The read after a sign-in. When paizo.com answered the sign-in with its form again, the password may have
         * been refused, and only this read can tell: if it fails, the step ends here, since trying it again would send
         * the password again (Maud's finding on #74).
         */
        private suspend fun <T> afterSignIn(reply: String, read: suspend () -> T): T {
            if (!SignInFormParser.isSignInPage(reply)) return read()
            try {
                return read()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                throw NotRetried(error)
            }
        }

        /** Submits the sign-in form and returns paizo.com's answer. */
        suspend fun submitSignIn(account: Credentials): String = post(signInRequest(account))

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
            val response = watchingForASlowAnswer { client.send(request) }
            tally?.received()
            return response
        }
    }

    /**
     * `send`, watched by a coroutine beside it that notes a slow answer once `slowAnswer` has passed. The watch is
     * stopped when the answer comes, or the call fails or is canceled, and its note, if it gave one, is taken back:
     * the Swift's `settle`, which runs whatever happens, so it runs here outside the cancellation.
     */
    private suspend fun <T> watchingForASlowAnswer(send: suspend () -> T): T = coroutineScope {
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

    /**
     * A step run through the retry policy, with the status bar told while it waits to try again, and then that it is
     * trying again. The note is taken back however the step ends: the Swift does so after a success and in its
     * `catch`, which a cancellation reaches too, so `finally` is the same.
     */
    private suspend fun <T> retrying(policy: RetryPolicy = retry, body: suspend () -> T): T {
        var retried = 0
        try {
            return policy.run(onRetry = { number, wait ->
                retried = number
                notes?.note(CallNote.retrying(number, policy.retries, wait))
            }) {
                if (retried > 0) notes?.note(CallNote.retrying(retried, policy.retries))
                body()
            }
        } catch (stopped: NotRetried) {
            throw stopped.failure
        } finally {
            if (retried > 0) notes?.note(null)
        }
    }

    /** A failure that ends its step without a retry, which `retrying` passes on as `failure` itself. */
    private class NotRetried(val failure: Exception) : Exception(failure)

    companion object {
        /** A guard against a pager that never ends. */
        private const val MAXIMUM_PAGES = 200

        private val pdfSignature = "%PDF".toByteArray(Charsets.US_ASCII)

        internal fun isPDF(data: ByteArray): Boolean =
            data.size >= pdfSignature.size && pdfSignature.indices.all { data[it] == pdfSignature[it] }

        /** How many pages follow the one read, by its range ("1 to 50 of 77"), at most `maximum`. */
        internal fun pagesAfter(range: PageRange?, maximum: Int): Int {
            if (range == null || range.last >= range.total) return 0
            val size = maxOf(1, range.last - range.first + 1)
            return minOf(maximum, (range.total - range.last + size - 1) / size)
        }
    }
}
