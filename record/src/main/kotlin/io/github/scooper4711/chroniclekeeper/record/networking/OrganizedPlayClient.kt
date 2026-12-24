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
import io.github.scooper4711.chroniclekeeper.record.parsing.SummaryPageParser
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.KeptPassword
import io.github.scooper4711.tabletopkit.http.HttpClient
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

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
    /** The kept account: the only way it is sent, and shared with whoever shows it. */
    private val password: KeptPassword,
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
    private val counted = SignedInReader(tally, http, readerSettings())

    /** Reads with their own count, which the refresh's bar leaves out: the boon PDFs (R1.7). */
    private val uncounted = SignedInReader(null, http, readerSettings())

    /**
     * Signs in with new credentials and keeps them only when paizo.com accepts them. The password is sent once, also
     * when the answer gets lost: paizo.com may have refused it, and only the user sends it again (#134). The form is
     * opened, and the page after it read, as often as the policy says (Maud's finding on #74).
     */
    suspend fun signIn(account: Credentials) {
        // A session of its own (#44): a session already signed in can't make a wrong password look right, and a
        // failed check can't leave the working session on another account. Once kept, the working session is dropped.
        val checking = SignedInReader(notes, http.freshSession(), readerSettings())
        checking.expect(3)
        val request = retrying { checking.signInForm() }(account)
        val (reply, check) = retrying(retry.limited(to = 0)) {
            checking.submit(request) { checking.get(endpoints.summaryPage, "Checking the sign-in") }
        }
        SignInReply.check(reply = reply, accountPage = check.text)
        // The user may have left the sign-in while paizo.com answered: then nothing is kept.
        currentCoroutineContext().ensureActive()
        password.keep(account)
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
        // The total counts the Adventure Card Society's sessions too, which the app leaves out (Stephen, 2026-12-19:
        // "We don't support those").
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

    private fun readerSettings() = SignedInReader.Settings(
        endpoints, password, SlowAnswerWatch(notes, slowAnswer),
        reading = { read -> retrying { read() } },
        onceMore = { signIn -> retrying(retry.limited(to = 1), signIn) }
    )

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
