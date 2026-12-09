package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import io.github.scooper4711.chroniclekeeper.record.parsing.SignInFormParser
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class OrganizedPlayClientTest {
    private val account = sampleAccount

    @Test
    fun readsTheWholeAccount() = runTest {
        val stub = signedInStub()
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val snapshot = client.fetchAccount()
        assertEquals(9, snapshot.characters.size)
        assertEquals(77, snapshot.sessions.size)
        assertEquals(5, snapshot.boons.size)
        assertEquals("Venture-Captain", snapshot.card?.title)
        assertEquals("file=OrgPlayIDCard.pdf", snapshot.card?.downloadURL?.let(::queryOf))
        val pager = assertNotNull(stub.sentRequests.firstOrNull { "/ajax/" in pathOf(it.url) })
        assertEquals(true, queryOf(pager.url)?.startsWith("_u=auc_"))
        assertEquals("XMLHttpRequest", pager.header("X-Requested-With"))
    }

    @Test
    fun downloadsTheIDCardTheSummaryLinksTo() = runTest {
        val stub = signedInStub()
        val card = "%PDF-1.4 a card".toByteArray()
        stub.on("downloadOrgPlayCard") { HttpResponse(card) }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore(account))
        val link = assertNotNull(client.fetchAccount().card)
        assertContentEquals(card, client.cardPDF(link))
    }

    @Test
    fun signsInWhenAPageAsksForAPassword() = runTest {
        val stub = signedInStub()
        val signIn = Fixture.text("sign-in")
        val summary = Fixture.text("summary")
        var asked = false
        stub.on("myAccount/player") { html(if (asked) summary else signIn).also { asked = true } }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore(account))
        assertEquals(9, client.fetchAccount().characters.size)
        val post = assertNotNull(stub.sentRequests.firstOrNull { it.method == HttpMethod.Post })
        assertTrue(pathOf(post.url).contains("/Store.woa/1/ajax/SESSIONID"))
        assertEquals(true, queryOf(post.url)?.startsWith("_u=SignInPageAjaxSignIn&"))
        val body = assertNotNull(post.body).toString(Charsets.UTF_8)
        assertTrue(body.contains("e=player%40example.com"))
        assertTrue(body.contains("zzz=s3cret+pass%26"))
        assertTrue(body.contains("path=organizedplay%2FmyAccount"))
        assertTrue(body.contains("AJAX_SUBMIT_BUTTON_NAME=0.1.15.11.3.1.3.2.3.3.7.3.2.1.3.1.1.5"))
    }

    @Test
    fun reportsMissingCredentials() = runTest {
        val stub = signedInStub()
        val signIn = Fixture.text("sign-in")
        stub.on("myAccount/player") { html(signIn) }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val error = assertFailsWith<OrganizedPlayError.NoCredentials> { client.fetchAccount() }
        assertEquals(OrganizedPlayError.NoCredentials(), error)
    }

    @Test
    fun reportsARejectedSignInWithPaizosWords() = runTest {
        val stub = signedInStub()
        val signIn = Fixture.text("sign-in")
        stub.on("myAccount/player") { html(signIn) }
        // Paizo's real answer to a wrong password (captured 2026-11-18 with a made-up account).
        val rejected = Fixture.text("sign-in-rejected-ajax")
        stub.on("/ajax/", HttpMethod.Post) { html(rejected) }
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(stub, store)
        val paizoSays = "That email address and password combination is not valid."
        val error = assertFailsWith<OrganizedPlayError.SignInRejected> { client.signIn(account) }
        assertEquals(OrganizedPlayError.SignInRejected(paizoSays), error)
        assertNull(store.load())
    }

    @Test
    fun aSignInThatLeadsNowhereIsASiteChange() = runTest {
        val stub = signedInStub()
        val signIn = Fixture.text("sign-in")
        stub.on("myAccount/player") { html(signIn) }
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(stub, store)
        val error = assertFailsWith<OrganizedPlayError> { client.signIn(account) }
        assertTrue(FailureMessage.isSiteChange(error))
        assertNull(store.load())
    }

    @Test
    fun aCaptchaStopsTheSignInBeforeSendingThePassword() = runTest {
        val stub = signedInStub()
        val signIn = Fixture.text("sign-in")
        stub.on("DirectAction/signIn") { html(signIn + "<div class=\"g-recaptcha\" data-sitekey=\"x\"></div>") }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val error = assertFailsWith<OrganizedPlayError.SignInChanged> { client.signIn(account) }
        assertEquals(
            OrganizedPlayError.SignInChanged("paizo.com now asks for a captcha, which the app can't answer"),
            error
        )
        assertTrue(stub.sentRequests.none { it.method == HttpMethod.Post })
    }

    /** During an outage paizo.com sent an error page with an OK status: that's the site down, not changed (#128). */
    @Test
    fun aPageWithoutAPasswordFieldIsAnOutage() = runTest {
        val stub = signedInStub()
        stub.on("DirectAction/signIn") { html("<html><body><h1>Service Unavailable</h1></body></html>") }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val error = assertFailsWith<OrganizedPlayError.SignInPageMissing> { client.signIn(account) }
        assertEquals(OrganizedPlayError.SignInPageMissing(), error)
        assertTrue(stub.sentRequests.none { it.method == HttpMethod.Post })
    }

    /** A sign-in page with its password field but without a part the app needs is still a changed site. */
    @Test
    fun aSignInPageMissingItsButtonIsAChange() = runTest {
        val stub = signedInStub()
        stub.on("DirectAction/signIn") { html("<form><input type=\"password\" name=\"p\"></form>") }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val error = assertFailsWith<ParsingError> { client.signIn(account) }
        assertTrue(FailureMessage.isSiteChange(error))
    }

    @Test
    fun keepsCredentialsThatWork() = runTest {
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(signedInStub(), store)
        client.signIn(account)
        assertEquals(account, store.load())
    }

    @Test
    fun reportsPagingThatStopsEarly() = runTest {
        val stub = signedInStub()
        stub.on("/ajax/") { html("<html><body><p>Session expired</p></body></html>") }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val error = assertFailsWith<OrganizedPlayError.IncompletePaging> { client.fetchAccount() }
        assertEquals(OrganizedPlayError.IncompletePaging(read = 50, total = 77), error)
    }

    @Test
    fun reportsHTTPErrors() = runTest {
        val stub = signedInStub()
        stub.on("myAccount/player") { HttpResponse(ByteArray(0), statusCode = 503) }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val error = assertFailsWith<OrganizedPlayError.Http> { client.fetchAccount() }
        assertEquals(OrganizedPlayError.Http("Reading the Summary tab", 503), error)
    }

    @Test
    fun errorsDescribeTheProblem() {
        assertEquals(true, OrganizedPlayError.IncompletePaging(read = 50, total = 77).message?.contains("50 of 77"))
        assertEquals(true, OrganizedPlayError.SignInRejected("").message?.contains("password"))
        assertEquals(true, OrganizedPlayError.SignInRejected("No such account.").message?.contains("No such account."))
    }

    @Test
    fun signInFormReadsItsFields() {
        val form = SignInFormParser.form(Fixture.text("sign-in"))
        assertEquals("e", form.emailField)
        assertEquals("zzz", form.passwordField)
        assertEquals("SignInPageAjaxSignIn", form.containerID)
        assertEquals(setOf("path", "o", "p", "c"), form.hiddenFields.keys)
        assertFailsWith<ParsingError> { SignInFormParser.form("<html><form></form></html>") }
    }
}
