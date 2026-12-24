package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest

/** The status bar says what the calls wait on, so a slow paizo.com doesn't look like a hung app (#158). */
class CallNoteTest {
    @Test
    fun aRetrySaysWhenItTriesAgain() {
        val note = CallNote.retrying(2, 5, 2.seconds)
        assertEquals("paizo.com stumbled. Trying again in 2 seconds (2 of 5)\u2026", note)
        assertTrue(CallNote.retrying(1, 5, 1.seconds).contains("in 1 second (1 of 5)"))
    }

    @Test
    fun theRetryPolicyTellsOfEachRetryBeforeItsWait() = runTest {
        val policy = RetryPolicy(retries = 5, step = 1.seconds) { }
        val heard = mutableListOf<Pair<Int, Duration>>()
        var tries = 0
        val made = policy.run(onRetry = { number, wait -> heard += number to wait }) {
            tries += 1
            if (tries < 3) throw OrganizedPlayError.SignInPageMissing()
            tries
        }
        assertEquals(3, made)
        assertEquals(listOf(1, 2), heard.map { it.first })
        assertEquals(listOf(1.seconds, 2.seconds), heard.map { it.second })
    }

    @Test
    fun aRetriedStepNotesItsRetryAndClearsItAfter() = runTest {
        val stub = signedInStub()
        val summary = Fixture.text("summary")
        var answered = 0
        stub.on("myAccount/player") {
            answered += 1
            HttpResponse(summary.toByteArray(Charsets.UTF_8), statusCode = if (answered == 1) 503 else 200)
        }
        val notes = Notes()
        val client = OrganizedPlayClient(
            stub, keptPassword(), tally = notes,
            retry = RetryPolicy(retries = 5, step = 1.seconds) { }, slowAnswer = 3600.seconds
        )
        client.fetchAccount()
        assertEquals(listOf(CallNote.retrying(1, 5, 1.seconds), CallNote.retrying(1, 5), null), notes.given)
    }

    @Test
    fun aSlowAnswerIsNotedWhileItIsAwaitedAndClearedAfter() = runTest {
        val notes = Notes()
        val http = SlowHttpClient(notes, signedInStub())
        val client = OrganizedPlayClient(
            http, keptPassword(), tally = notes, slowAnswer = Duration.ZERO
        )
        val page = "https://paizo.com/myAccount/player"
        val pdf = client.cardPDF(OrganizedPlayCardLink(title = "Venture-Captain", downloadURL = page))
        assertNull(pdf)
        val given = notes.given
        assertEquals(CallNote.SLOW, given.first())
        assertNull(given.last())
    }

    /** The note reaches the status bar's progress through the client's tally, and a new refresh clears it. */
    @Test
    fun aNoteReachesTheBarAndANewRefreshClearsIt() {
        val progress = RefreshProgress()
        val tally: RequestTally = progress
        tally.note("paizo.com stumbled.")
        assertEquals("paizo.com stumbled.", progress.note)
        assertEquals("paizo.com stumbled.", progress.state.value.note)
        progress.reset()
        assertNull(progress.note)
    }

    /** The slow note waits the whole `slowAnswer` on the coroutine's clock, and an answer before it says nothing. */
    @Test
    fun onlyAnAnswerSlowerThanFiveSecondsIsNoted() = runTest {
        val notes = Notes()
        val stub = signedInStub()
        val client = OrganizedPlayClient(DelayedHttpClient(stub, 4.seconds), keptPassword(), tally = notes)
        client.fetchAccount()
        assertTrue(notes.given.isEmpty(), "${notes.given}")
        val slow = OrganizedPlayClient(DelayedHttpClient(stub, 6.seconds), keptPassword(), tally = notes)
        val page = OrganizedPlayCardLink(title = "Venture-Captain", downloadURL = "https://paizo.com/myAccount/player")
        val reading = async { slow.cardPDF(page) }
        delay(5.seconds + 1.seconds / 2)
        assertEquals(listOf<String?>(CallNote.SLOW), notes.given)
        assertNull(reading.await())
        assertEquals(listOf(CallNote.SLOW, null), notes.given)
    }

    /** A call canceled while its slow note is up takes the note back on its way out. */
    @Test
    fun aCanceledSlowAnswerTakesItsNoteBack() = runTest {
        val notes = Notes()
        val client = OrganizedPlayClient(
            DelayedHttpClient(signedInStub(), 60.seconds), keptPassword(), tally = notes
        )
        val reading = async { client.fetchAccount() }
        delay(10.seconds)
        reading.cancel()
        reading.join()
        assertEquals(listOf(CallNote.SLOW, null), notes.given)
    }

    /** A boon's download isn't counted by the refresh's bar, but its retries are noted there as the Swift does. */
    @Test
    fun aBoonDownloadsRetryIsNotedToo() = runTest {
        val stub = signedInStub()
        var answered = 0
        stub.on("downloadBoon") {
            answered += 1
            HttpResponse("%PDF-1.4 a boon".toByteArray(), statusCode = if (answered == 1) 502 else 200)
        }
        val notes = Notes()
        val client = OrganizedPlayClient(
            stub, keptPassword(InMemoryCredentialStore(sampleAccount)), tally = notes,
            retry = RetryPolicy(retries = 5, step = 2.seconds) { }
        )
        val boon = client.fetchAccount().boons.first()
        notes.clear()
        client.pdf(boon)
        assertEquals(listOf(CallNote.retrying(1, 5, 2.seconds), CallNote.retrying(1, 5), null), notes.given)
    }

    /** Records each note, and lets a stub wait until a given one has been given. */
    private class Notes : RequestTally {
        private val list = MutableStateFlow(emptyList<String?>())
        val given: List<String?>
            get() = list.value

        override fun expect(count: Int) = Unit

        override fun received() = Unit

        override fun note(text: String?) {
            list.update { it + text }
        }

        fun clear() {
            list.value = emptyList()
        }

        suspend fun until(text: String) {
            list.first { text in it }
        }
    }

    /** Answers only once the slow note is up, as a paizo.com that takes its time would. */
    private class SlowHttpClient(private val notes: Notes, private val base: HttpClient) : HttpClient {
        override fun freshSession(): HttpClient = SlowHttpClient(notes, base.freshSession())

        override fun forgetSession() = base.forgetSession()

        override suspend fun send(request: HttpRequest): HttpResponse {
            notes.until(CallNote.SLOW)
            return base.send(request)
        }
    }

    /** Answers after `wait` on the coroutine's clock. */
    private class DelayedHttpClient(private val base: HttpClient, private val wait: Duration) : HttpClient {
        override fun freshSession(): HttpClient = DelayedHttpClient(base.freshSession(), wait)

        override fun forgetSession() = base.forgetSession()

        override suspend fun send(request: HttpRequest): HttpResponse {
            delay(wait)
            return base.send(request)
        }
    }
}
