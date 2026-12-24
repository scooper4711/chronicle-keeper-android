package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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
        val client = OrganizedPlayClient(stub, store, retry = policy)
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
        val client = OrganizedPlayClient(stub, store, retry = policy)
        client.signIn(sampleAccount)
        assertEquals(1, posts(stub))
        assertEquals(sampleAccount, store.load())
    }

    /**
     * A typed password's POST that times out is tried once more, not five times: paizo.com may have refused it before
     * its answer was lost (Maud and Alex, chronicle-keeper#196).
     */
    @Test
    fun aTypedPasswordWhosePostTimesOutIsSentTwice() = runTest {
        val stub = signedInStub()
        stub.on("/ajax/", HttpMethod.Post) { throw SocketTimeoutException("timeout") }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore(), retry = policy)
        assertFailsWith<SocketTimeoutException> { client.signIn(sampleAccount) }
        assertEquals(2, posts(stub))
    }

    /**
     * The POST's retry sends the form of the first try and doesn't open the sign-in page again: if paizo.com took the
     * first POST and only its answer was lost, a new sign-in page in that signed-in session may have no password field.
     */
    @Test
    fun aRetriedPostReusesTheFormItWasGiven() = runTest {
        val stub = signedInStub()
        var answered = 0
        stub.on("/ajax/", HttpMethod.Post) {
            answered += 1
            if (answered == 1) throw SocketTimeoutException("timeout") else html("<html></html>")
        }
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(stub, store, retry = policy)
        client.signIn(sampleAccount)
        assertEquals(1, stub.sentRequests.count { "DirectAction/signIn" in it.url })
        assertEquals(2, posts(stub))
        assertEquals(sampleAccount, store.load())
    }

    @Test
    fun aStoredPasswordThatIsRefusedIsSentOnceWhenThePageAfterFails() = runTest {
        val stub = signInThenUnavailable("myAccount/player")
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore(sampleAccount), retry = policy)
        val error = assertFailsWith<HttpStatusError> { client.fetchAccount() }
        assertEquals(503, error.status)
        assertEquals(1, posts(stub))
    }

    @Test
    fun aStoredPasswordThatIsRefusedIsSentOnceWhenThePDFAfterFails() = runTest {
        val stub = signInThenUnavailable("downloadOrgPlayCard")
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore(sampleAccount), retry = policy)
        val link = OrganizedPlayCardLink(title = "Venture-Captain", downloadURL = CARD)
        val error = assertFailsWith<HttpStatusError> { client.cardPDF(link) }
        assertEquals(503, error.status)
        assertEquals(1, posts(stub))
    }

    /**
     * paizo.com when signed out and stumbling: `path` asks for a password and then fails, by turns, and a submitted
     * password is refused. Each try of a step meets the sign-in page again, so a retry of the whole step would send
     * the password each time.
     */
    private fun signInThenUnavailable(path: String): StubHttpClient {
        val stub = signedInStub()
        val signIn = Fixture.text("sign-in")
        var answered = 0
        stub.on(path) { answered += 1; if (answered % 2 == 1) html(signIn) else unavailable() }
        stub.on("/ajax/", HttpMethod.Post) { html(Fixture.text("sign-in-rejected-ajax")) }
        return stub
    }

    private fun unavailable() = HttpResponse(ByteArray(0), statusCode = 503)

    private fun posts(stub: StubHttpClient) = stub.sentRequests.count { it.method == HttpMethod.Post }

    private companion object {
        const val CARD = "https://paizo.com/organizedplay/myAccount/downloadOrgPlayCard?file=OrgPlayIDCard.pdf"
    }
}
