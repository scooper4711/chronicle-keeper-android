package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.parsing.BoonsPageParser
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private const val BASE = "https://paizo.com"
private val pdfBytes = "%PDF-1.4 a boon".toByteArray()

private fun fixtureBoons(): List<Boon> = BoonsPageParser.boons(Fixture.text("boons"), BASE)

class BoonDownloadTest {
    private fun stub(answer: () -> HttpResponse): StubHttpClient {
        val stub = StubHttpClient()
        val summary = Fixture.text("summary")
        val signIn = Fixture.text("sign-in")
        stub.on("myAccount/player") { html(summary) }
        stub.on("DirectAction/signIn") { html(signIn) }
        stub.on("/ajax/", HttpMethod.Post) { html("<html></html>") }
        stub.on("downloadBoonPDF") { answer() }
        return stub
    }

    @Test
    fun aPDFComesBack() = runTest {
        val http = stub { HttpResponse(pdfBytes) }
        val client = OrganizedPlayClient(http, keptPassword())
        assertContentEquals(pdfBytes, client.pdf(fixtureBoons()[1]))
    }

    @Test
    fun aPageInsteadOfAPDFMeansNotAvailable() = runTest {
        val page = html("<html>Must have played it first</html>")
        val client = OrganizedPlayClient(stub { page }, keptPassword())
        assertNull(client.pdf(fixtureBoons()[0]))
    }

    @Test
    fun signsInWhenTheDownloadAsksForAPassword() = runTest {
        val signIn = Fixture.text("sign-in")
        var asked = false
        val stub = stub { (if (asked) HttpResponse(pdfBytes) else html(signIn)).also { asked = true } }
        val account = Credentials(email = "player@example.com", password = "secret")
        val client = OrganizedPlayClient(stub, keptPassword(InMemoryCredentialStore(account)))
        assertContentEquals(pdfBytes, client.pdf(fixtureBoons()[1]))
        assertTrue(stub.sentRequests.any { it.method == HttpMethod.Post })
    }

    @Test
    fun aDownloadThatStillAsksForAPasswordIsARefusal() = runTest {
        val signIn = Fixture.text("sign-in")
        val stub = stub { html(signIn) }
        stub.on("/ajax/", HttpMethod.Post) { html(signIn) }
        val account = Credentials(email = "player@example.com", password = "secret")
        val client = OrganizedPlayClient(stub, keptPassword(InMemoryCredentialStore(account)))
        assertFailsWith<OrganizedPlayError.SignInRejected> { client.pdf(fixtureBoons()[1]) }
    }

    @Test
    fun aDownloadThatGivesAPageAfterSigningInIsNotAvailable() = runTest {
        val signIn = Fixture.text("sign-in")
        var asked = false
        val stub = stub { html(if (asked) "<html>Must have played it first</html>" else signIn).also { asked = true } }
        val account = Credentials(email = "player@example.com", password = "secret")
        val client = OrganizedPlayClient(stub, keptPassword(InMemoryCredentialStore(account)))
        assertNull(client.pdf(fixtureBoons()[1]))
    }
}
