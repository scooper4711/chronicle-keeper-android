package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.accounts.KeptPasswordError
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest

/**
 * A password paizo.com has answered is never sent again by a retry (Maud's finding on #74): a wrong one sent six
 * times could lock the account. Only the read after the sign-in is tried again.
 */
class SignInRetryTest {
    private val policy = RetryPolicy(retries = 5, step = 1.seconds) { }

    @Test
    fun aRefusedPasswordIsSentOnceWhenTheCheckPageFails() = runTest {
        val stub = signedInStub()
        stub.on("/ajax/", HttpMethod.Post) { html(Fixture.text("sign-in-rejected-ajax")) }
        stub.on("myAccount/player") { unavailable() }
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(stub, keptPassword(store), retry = policy)
        val error = assertFailsWith<HttpStatusError> { client.signIn(sampleAccount) }
        assertEquals(503, error.status)
        assertEquals(1, posts(stub))
        assertNull(store.load())
    }

    @Test
    fun anAcceptedSignInWhoseCheckPageFailsOnceIsSentOnceAndKept() = runTest {
        val stub = signedInStub()
        val summary = Fixture.text("summary")
        var answered = 0
        stub.on("myAccount/player") { answered += 1; if (answered == 1) unavailable() else html(summary) }
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(stub, keptPassword(store), retry = policy)
        client.signIn(sampleAccount)
        assertEquals(1, posts(stub))
        assertEquals(sampleAccount, store.load())
    }

    /** paizo.com may have refused it before its answer was lost, so only the user sends it again (#134). */
    @Test
    fun aTypedPasswordWhosePostTimesOutIsSentOnce() = runTest {
        val stub = signedInStub()
        stub.on("/ajax/", HttpMethod.Post) { throw SocketTimeoutException("timeout") }
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(stub, keptPassword(store), retry = policy)
        assertFailsWith<SocketTimeoutException> { client.signIn(sampleAccount) }
        assertEquals(1, posts(stub))
        assertNull(store.load())
    }

    /**
     * The stored password's second try sends the form of the first and doesn't open the sign-in page again: if
     * paizo.com took the first one and only its answer was lost, a new page may have no password field.
     */
    @Test
    fun aStoredPasswordWhoseAnswerIsLostIsSentOnceMoreWithTheSameForm() = runTest {
        val stub = signedInStub()
        val pages = mutableListOf("sign-in", "summary")
        stub.on("myAccount/player") { html(Fixture.text(if (pages.size > 1) pages.removeAt(0) else pages[0])) }
        var answered = 0
        stub.on("/ajax/", HttpMethod.Post) {
            answered += 1
            if (answered == 1) throw SocketTimeoutException("timeout") else html("<html></html>")
        }
        val password = keptPassword(InMemoryCredentialStore(sampleAccount))
        OrganizedPlayClient(stub, password, retry = policy).fetchAccount()
        assertEquals(1, stub.sentRequests.count { "DirectAction/signIn" in it.url })
        assertEquals(2, posts(stub))
    }

    @Test
    fun aStoredPasswordThatIsRefusedIsSentOnceWhenThePageAfterFailsOnce() = runTest {
        val stub = signInThenUnavailable("myAccount/player", failures = 1)
        val client = OrganizedPlayClient(stub, keptPassword(InMemoryCredentialStore(sampleAccount)), retry = policy)
        assertFailsWith<KeptPasswordError.Refused> { client.fetchAccount() }
        assertEquals(1, posts(stub))
    }

    @Test
    fun aStoredPasswordThatIsRefusedIsSentOnceWhenThePDFAfterFailsOnce() = runTest {
        val stub = signInThenUnavailable("downloadOrgPlayCard", failures = 1)
        val client = OrganizedPlayClient(stub, keptPassword(InMemoryCredentialStore(sampleAccount)), retry = policy)
        val link = OrganizedPlayCardLink(title = "Venture-Captain", downloadURL = CARD)
        assertFailsWith<KeptPasswordError.Refused> { client.cardPDF(link) }
        assertEquals(1, posts(stub))
    }

    /** Then nobody knows whether paizo.com took it, and the step ends without sending it again. */
    @Test
    fun aStoredPasswordIsSentOnceWhenThePageAfterKeepsFailing() = runTest {
        val stub = signInThenUnavailable("myAccount/player", failures = 6)
        val password = keptPassword(InMemoryCredentialStore(sampleAccount))
        val client = OrganizedPlayClient(stub, password, retry = policy)
        val error = assertFailsWith<HttpStatusError> { client.fetchAccount() }
        assertEquals(503, error.status)
        assertEquals(1, posts(stub))
        assertFalse(password.isRefused)
    }

    /**
     * paizo.com when signed out and stumbling: `path` asks for a password, fails so many times, and asks again. A
     * submitted password is refused.
     */
    private fun signInThenUnavailable(path: String, failures: Int): StubHttpClient {
        val stub = signedInStub()
        val signIn = Fixture.text("sign-in")
        var answered = 0
        stub.on(path) { answered += 1; if (answered in 2..failures + 1) unavailable() else html(signIn) }
        stub.on("/ajax/", HttpMethod.Post) { html(Fixture.text("sign-in-rejected-ajax")) }
        return stub
    }

    private fun unavailable() = HttpResponse(ByteArray(0), statusCode = 503)

    private fun posts(stub: StubHttpClient) = stub.sentRequests.count { it.method == HttpMethod.Post }

    private companion object {
        const val CARD = "https://paizo.com/organizedplay/myAccount/downloadOrgPlayCard?file=OrgPlayIDCard.pdf"
    }
}
