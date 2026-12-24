package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.parsing.PageRange
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class RefreshProgressCountTest {
    private val account = Credentials(email = "player@example.com", password = "s3cret")

    /**
     * paizo.com with the fixtures' account (77 sessions on 2 pages); `asksForPassword` makes the Summary tab ask for a
     * sign-in first.
     */
    private fun stub(asksForPassword: Boolean = false): StubHttpClient {
        val stub = signedInStub()
        val summary = Fixture.text("summary")
        val signIn = Fixture.text("sign-in")
        var asked = !asksForPassword
        stub.on("myAccount/player") { html(if (asked) summary else signIn).also { asked = true } }
        return stub
    }

    @Test
    fun readingTheAccountExpectsEachPageAndCountsEachAnswer() = runTest {
        val stub = stub()
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(), tally = progress)
        client.fetchAccount()
        assertEquals(stub.sentRequests.size, progress.answered)
        assertEquals(4, progress.expected)
    }

    @Test
    fun aSignInOnTheWayIsExpectedToo() = runTest {
        val stub = stub(asksForPassword = true)
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(InMemoryCredentialStore(account)), tally = progress)
        client.fetchAccount()
        assertEquals(stub.sentRequests.size, progress.answered)
        assertEquals(7, progress.expected)
    }

    @Test
    fun theCardAndABoonAreEachExpected() = runTest {
        val stub = stub()
        stub.on("downloadOrgPlayCard") { HttpResponse("%PDF card".toByteArray()) }
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(), tally = progress)
        val link = OrganizedPlayCardLink(
            title = "Organized Play",
            downloadURL = "https://paizo.com/downloadOrgPlayCard"
        )
        client.cardPDF(link)
        assertTrue(progress.expected == 1 && progress.answered == 1)
    }

    @Test
    fun boonPDFsAreLeftToTheirOwnCount() = runTest {
        val stub = stub()
        stub.on("boonDownload") { HttpResponse("%PDF boon".toByteArray()) }
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(), tally = progress)
        val fields = BoonFields(name = "Wayfinder", downloadURL = "https://paizo.com/boonDownload")
        client.pdf(Boon(fields))
        assertTrue(progress.expected == 0 && progress.answered == 0)
    }

    @Test
    fun thePagesStillToReadComeFromTheRange() {
        val cases = listOf(
            PageRange(first = 1, last = 50, total = 200) to 3,
            PageRange(first = 1, last = 50, total = 50) to 0,
            PageRange(first = 1, last = 50, total = 51) to 1,
            PageRange(first = 1, last = 50, total = 100_000) to 9
        )
        for ((range, pages) in cases) {
            assertEquals(pages, OrganizedPlayClient.pagesAfter(range, maximum = 9), "range $range")
        }
    }

    @Test
    fun aPageWithoutARangeHasNoPagesAfterIt() {
        assertEquals(0, OrganizedPlayClient.pagesAfter(null, maximum = 9))
    }

    @Test
    fun aBoonDownloadThatAsksForASignInIsNotCountedEither() = runTest {
        val stub = stub()
        var asked = false
        val signIn = Fixture.text("sign-in")
        stub.on("boonDownload") {
            (if (asked) HttpResponse("%PDF boon".toByteArray()) else html(signIn)).also { asked = true }
        }
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(InMemoryCredentialStore(account)), tally = progress)
        client.pdf(Boon(BoonFields(name = "Wayfinder", downloadURL = "https://paizo.com/boonDownload")))
        assertEquals(4, stub.sentRequests.size)
        assertTrue(progress.expected == 0 && progress.answered == 0)
    }
}
