package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.CardGameRows
import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import io.github.scooper4711.tabletopkit.http.html
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The port's own tests of the client: the reward lists, the pager's guard and the sign-in's failures. */
class OrganizedPlayClientReadingTest {
    @Test
    fun theRewardListsAreEachOpenedAndRead() = runTest {
        val stub = signedInStub()
        val lists = mapOf(
            "0.Rewards.1." to "reward-list-chronicle-pfs2-ajax",
            "0.Rewards.2." to "reward-list-game-pfs2-ajax",
            "0.Rewards.4." to "reward-list-chronicle-sfs-ajax",
            "0.Rewards.5." to "reward-list-game-sfs-ajax"
        )
        for ((fragment, fixture) in lists) {
            val page = Fixture.text(fixture)
            stub.on(fragment) { html(page) }
        }
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(), tally = progress)
        val catalog = client.rewardCatalog()
        assertTrue(catalog.offers.isNotEmpty())
        val ajax = stub.sentRequests.filter { "/ajax/" in it.url }
        assertEquals(4, ajax.size)
        assertTrue(ajax.all { it.header("X-Requested-With") == "XMLHttpRequest" })
        assertTrue(ajax.all { queryOf(it.url)?.startsWith("_u=") == true })
        assertEquals(stub.sentRequests.size, progress.answered)
        assertEquals(progress.answered, progress.expected)
    }

    @Test
    fun aPagerThatNeverEndsStopsAtTheGuard() = runTest {
        val stub = signedInStub()
        val endless = withRange(Fixture.text("sessions-page1"), "1 to 50 of 100000")
        stub.on("myAccount/allsessions") { html(endless) }
        stub.on("/ajax/") { html(endless) }
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(), tally = progress)
        val error = assertFailsWith<OrganizedPlayError.IncompletePaging> { client.fetchAccount() }
        assertEquals(OrganizedPlayError.IncompletePaging(read = 200 * 50, total = 100_000), error)
        assertEquals(199, stub.sentRequests.count { "/ajax/" in it.url })
        // The Summary tab and 200 pages were answered; the Boons tab, expected too, was never asked for.
        assertEquals(201, progress.answered)
        assertEquals(202, progress.expected)
    }

    @Test
    fun aPagerLongerThanItsRangeSaidExpectsEachFurtherPage() = runTest {
        val stub = signedInStub()
        val longer = withRange(Fixture.text("sessions-page1"), "51 to 100 of 150")
        val last = Fixture.text("sessions-page2-ajax")
        var pages = 0
        stub.on("/ajax/") { html(if (pages++ == 0) longer else last) }
        val progress = RefreshProgress()
        val client = OrganizedPlayClient(stub, keptPassword(), tally = progress)
        val error = assertFailsWith<OrganizedPlayError.IncompletePaging> { client.fetchAccount() }
        assertEquals(OrganizedPlayError.IncompletePaging(read = 50 + 50 + 27, total = 77), error)
        assertEquals(4, progress.answered)
        assertEquals(5, progress.expected)
    }

    @Test
    fun cardGameSessionsCountTowardTheTotalButAreNotKept() = runTest {
        val stub = signedInStub()
        stub.on("myAccount/allsessions") { html(withRange(Fixture.text("sessions-page1"), "1 to 50 of 80")) }
        val last = CardGameRows.added(Fixture.text("sessions-page2-ajax"), CardGameRows.SESSION.repeat(3))
        stub.on("/ajax/") { html(withRange(last, "51 to 80 of 80")) }
        val account = OrganizedPlayClient(stub, keptPassword()).fetchAccount()
        assertEquals(77, account.sessions.size)
    }

    @Test
    fun aMissingSessionIsStillFoundBesideCardGameSessions() = runTest {
        val stub = signedInStub()
        stub.on("myAccount/allsessions") { html(withRange(Fixture.text("sessions-page1"), "1 to 50 of 81")) }
        val last = CardGameRows.added(Fixture.text("sessions-page2-ajax"), CardGameRows.SESSION.repeat(3))
        stub.on("/ajax/") { html(withRange(last, "51 to 81 of 81")) }
        val error = assertFailsWith<OrganizedPlayError.IncompletePaging> {
            OrganizedPlayClient(stub, keptPassword()).fetchAccount()
        }
        assertEquals(OrganizedPlayError.IncompletePaging(read = 80, total = 81), error)
    }

    @Test
    fun aRowOfTwelveCellsThatIsNoCardGameStillStopsTheRefresh() = runTest {
        val stub = signedInStub()
        stub.on("myAccount/allsessions") { html(withRange(Fixture.text("sessions-page1"), "1 to 50 of 81")) }
        val rows = CardGameRows.SESSION.repeat(3) + CardGameRows.NOT_A_CARD_GAME
        val last = CardGameRows.added(Fixture.text("sessions-page2-ajax"), rows)
        stub.on("/ajax/") { html(withRange(last, "51 to 81 of 81")) }
        val error = assertFailsWith<OrganizedPlayError.IncompletePaging> {
            OrganizedPlayClient(stub, keptPassword()).fetchAccount()
        }
        assertEquals(OrganizedPlayError.IncompletePaging(read = 80, total = 81), error)
    }

    /** The page with its "1 to 50 of 77" written as `range` instead. */
    private fun withRange(html: String, range: String): String =
        Regex("""\d+\s+to\s+\d+\s+of\s+\d+""").replaceFirst(html, range)

    @Test
    fun aRefusedPostIsAnHttpFailureOfTheSignIn() = runTest {
        val stub = signedInStub()
        stub.on("/ajax/", HttpMethod.Post) { HttpResponse(ByteArray(0), statusCode = 500) }
        val client = OrganizedPlayClient(stub, keptPassword())
        val error = assertFailsWith<HttpStatusError> { client.signIn(sampleAccount) }
        assertEquals(HttpStatusError("Signing in", 500), error)
        assertTrue(FailureMessage.text(error).contains("Try again later"))
    }

    @Test
    fun aFailedSignInKeepsNothingAndSaysNothingOfTheAccount() = runTest {
        val stub = signedInStub()
        stub.on("myAccount/player") { html(Fixture.text("sign-in")) }
        stub.on("/ajax/", HttpMethod.Post) { html(Fixture.text("sign-in-rejected-ajax")) }
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(stub, keptPassword(store))
        val error = assertFailsWith<OrganizedPlayError> { client.signIn(sampleAccount) }
        val said = listOf(error.message.orEmpty(), error.toString(), FailureMessage.text(error))
        for (text in said) {
            assertTrue("s3cret" !in text && "player@" !in text && "SESSIONID" !in text, text)
        }
        assertEquals(null, store.load())
    }

    @Test
    fun anIncompleteStoredAccountIsNoAccount() = runTest {
        val stub = signedInStub()
        stub.on("myAccount/player") { html(Fixture.text("sign-in")) }
        val incomplete = InMemoryCredentialStore(Credentials("player@example.com", ""))
        val client = OrganizedPlayClient(stub, keptPassword(incomplete))
        assertFailsWith<OrganizedPlayError.NoCredentials> { client.fetchAccount() }
    }

    @Test
    fun onlyAPDFsOwnBytesCountAsAPDF() {
        assertTrue(OrganizedPlayClient.isPDF("%PDF-1.7".toByteArray()))
        assertTrue(!OrganizedPlayClient.isPDF("%PD".toByteArray()))
        assertTrue(!OrganizedPlayClient.isPDF("<html>%PDF".toByteArray()))
    }
}
