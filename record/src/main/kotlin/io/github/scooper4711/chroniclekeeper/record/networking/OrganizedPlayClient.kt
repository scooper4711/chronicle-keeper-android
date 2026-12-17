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

/**
 * Signs in to paizo.com and reads the player's characters, sessions and boons, and the lists of free rewards. It only
 * ever reads.
 *
 * The Swift's is an actor, but it holds nothing that changes, so a plain class does the same here; the requests go
 * one at a time because the `HttpClient` it is given is a `PacedHttpClient`. Five arguments, as the Swift has them:
 * the last three have defaults and are given by name.
 */
class OrganizedPlayClient(
    private val http: HttpClient,
    private val credentials: CredentialStore,
    private val endpoints: OrganizedPlayEndpoints = OrganizedPlayEndpoints(),
    /** Told of each request coming and each answer, for a refresh's progress bar (R1.18). */
    tally: RequestTally? = null,
    /** How a step is tried again when paizo.com stumbles (R9.8); the app passes `RetryPolicy.PAIZO`. */
    private val retry: RetryPolicy = RetryPolicy.NONE
) : BoonSource, RewardCatalogSource, OrganizedPlayCardSource {
    /** Reads whose requests the refresh's progress bar counts. */
    private val counted = Reader(tally)

    /** Reads with their own count, which the refresh's bar leaves out: the boon PDFs (R1.7). */
    private val uncounted = Reader(null)

    /** Signs in with new credentials and keeps them only when paizo.com accepts them. */
    suspend fun signIn(account: Credentials) {
        counted.expect(3)
        retry.run {
            val reply = counted.submitSignIn(account)
            val check = counted.get(endpoints.summaryPage, "Checking the sign-in")
            SignInReply.check(reply = reply, accountPage = check.text)
        }
        credentials.save(account)
    }

    suspend fun fetchAccount(): AccountSnapshot {
        // The Summary tab, the Sessions tab's first page and the Boons tab; more pages and a sign-in as they come.
        counted.expect(3)
        val (characters, card) = retry.run {
            val summary = counted.signedInPage(endpoints.summaryPage, "Reading the Summary tab")
            Pair(SummaryPageParser.characters(summary), SummaryPageParser.cardLink(summary, endpoints.base))
        }
        // The Sessions tab's pages chain, so a failure anywhere reads them again from the first.
        val sessions = retry.run { allSessions() }
        val boons = retry.run {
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
    override suspend fun pdf(boon: Boon): ByteArray? = retry.run {
        uncounted.signedInPDF(boon.downloadURL, "Downloading the boon ${boon.name}")
    }

    /** Downloads the player's Organized Play ID card, signing in first when paizo.com asks for it. */
    override suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray? {
        counted.expect(1)
        return retry.run { counted.signedInPDF(link.downloadURL, "Downloading your ${link.title} card") }
    }

    /**
     * Opens each list of free rewards on the Boons tab, as the page's own "click to expand" does, and reads it.
     * Nothing is chosen or bought: each is a request for the list.
     */
    override suspend fun rewardCatalog(): RewardCatalog {
        counted.expect(1)
        val lists = retry.run {
            val page = counted.signedInPage(endpoints.boonsPage, "Reading the Boons tab")
            RewardListParser.links(page)
        }
        val offers = mutableListOf<RewardOffer>()
        counted.expect(lists.size)
        for (list in lists) {
            val url = endpoints.ajaxUpdate(list.link.path, list.link.containerID)
            offers += retry.run {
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
            pagesRead += 1
        }
        checkComplete(sessions, expectedTotal)
        return sessions
    }

    /** The page's "next" link while there is one, its range says more follow, and the guard allows another. */
    private fun nextPage(page: SessionsPage, pagesRead: Int) =
        page.nextPage?.takeIf { page.range?.isLastPage == false && pagesRead < MAXIMUM_PAGES }

    private fun checkComplete(sessions: List<PlayedSession>, total: Int?) {
        if (total == null || sessions.size == total) return
        throw OrganizedPlayError.IncompletePaging(read = sessions.size, total = total)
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
    private inner class Reader(private val tally: RequestTally?) {
        fun expect(count: Int) {
            tally?.expect(count)
        }

        /** A page's HTML, signing in with the stored credentials first when paizo.com asks for them. */
        suspend fun signedInPage(url: String, operation: String): String {
            val response = get(url, operation)
            if (!SignInFormParser.isSignInPage(response.text)) return response.text
            expect(3)
            val reply = submitSignIn(storedAccount())
            val retry = get(url, operation)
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
            val retry = get(url, operation)
            if (isPDF(retry.data)) return retry.data
            SignInReply.check(reply = reply, accountPage = retry.text)
            return null
        }

        /** Submits the sign-in form and returns paizo.com's answer. */
        suspend fun submitSignIn(account: Credentials): String {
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
            val request = HttpRequest.postAjaxForm(url, form.fields(account))
            return answer(request).validated("Signing in").text
        }

        suspend fun get(url: String, operation: String): HttpResponse =
            answer(HttpRequest(url)).validated(operation)

        suspend fun ajaxGet(url: String, operation: String): HttpResponse =
            answer(HttpRequest.ajaxGet(url)).validated(operation)

        /** paizo.com's answer, counted for the progress bar whatever its status. */
        private suspend fun answer(request: HttpRequest): HttpResponse {
            val response = http.send(request)
            tally?.received()
            return response
        }
    }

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
