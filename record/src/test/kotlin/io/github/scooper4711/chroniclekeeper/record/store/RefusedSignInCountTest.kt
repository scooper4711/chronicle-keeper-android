package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.networking.RetryPolicy
import io.github.scooper4711.chroniclekeeper.record.networking.sampleAccount
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.accounts.InMemoryRefusalMark
import io.github.scooper4711.tabletopkit.accounts.KeptPassword
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html
import java.io.File
import java.net.SocketTimeoutException
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/**
 * How often the kept password goes out when paizo.com refuses it, or when the answer to the sign-in is lost: a row of
 * refusals could lock the account. The made-up site asks for the password on every page, as when signed out.
 */
class RefusedSignInCountTest {
    @TempDir
    lateinit var base: File

    /** What the device keeps from one launch to the next. */
    private val credentials = InMemoryCredentialStore(sampleAccount)
    private val mark = InMemoryRefusalMark()

    @Test
    fun aRefreshSendsARefusedPasswordOnce() = storeTest { scope ->
        val site = site { html(Fixture.text("sign-in-rejected-ajax")) }
        val session = launch(site, scope, readBefore = true)
        session.liveStore.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(1, signIns(site))
    }

    /** Neither a new launch nor Refresh sends it again, and paizo.com isn't even asked for its sign-in page. */
    @Test
    fun aRefusedPasswordIsNotSentAgainUntilTheUserSignsInAnew() = storeTest { scope ->
        val site = site { html(Fixture.text("sign-in-rejected-ajax")) }
        launch(site, scope, readBefore = true).liveStore.refresh()
        assertEquals(1, signIns(site))
        val pagesBefore = signInPages(site)

        val session = launch(site, scope, readBefore = true)
        session.startBoons()
        session.refreshAsAsked()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(1, pagesBefore), listOf(signIns(site), signInPages(site)))
        assertEquals(
            "paizo.com didn't accept your password. Update your password to go on.",
            session.liveStore.errorMessage.value
        )

        session.signOut()
        assertFalse(mark.isSet)
        session.signIn(sampleAccount)
        assertEquals(2, signIns(site), "the user's own sign-in")
    }

    /** The new password goes out once, with the kept account's email; a refused one changes nothing that is kept. */
    @Test
    fun aNewPasswordIsSentOnceForTheKeptAccount() = storeTest { scope ->
        val site = site { html(Fixture.text("sign-in-rejected-ajax")) }
        val session = launch(site, scope, readBefore = true)
        assertFalse(session.isPasswordRefused)
        session.liveStore.refresh()
        assertTrue(session.isPasswordRefused)

        session.updatePassword("a new one")
        assertEquals(2, signIns(site), "the refresh and the new password")
        val sent = String(assertNotNull(site.sentRequests.last { it.method == HttpMethod.Post }.body), Charsets.UTF_8)
        assertTrue(URLEncoder.encode(sampleAccount.email, "UTF-8") in sent)
        assertEquals(sampleAccount, credentials.load())
        assertTrue(session.isPasswordRefused)

        assertNotNull(session.signInError.value)
        session.forgetSignInError()
        assertNull(session.signInError.value)
    }

    @Test
    fun withoutAnAccountThereIsNoPasswordToUpdate() = storeTest { scope ->
        val site = site { html(Fixture.text("sign-in-rejected-ajax")) }
        val session = launch(site, scope, readBefore = true)
        session.liveStore.refresh()
        session.signOut()
        assertFalse(session.isPasswordRefused)
        session.updatePassword("a new one")
        assertEquals(1, signIns(site), "the refresh alone")
    }

    @Test
    fun withoutAnAnswerEachRefreshTheUserAsksForSendsItOnce() = storeTest { scope ->
        val site = site { throw SocketTimeoutException("timeout") }
        val session = launch(site, scope, readBefore = true)
        val sent = mutableListOf<Int>()
        repeat(2) {
            session.liveStore.refresh()
            sent += signIns(site)
        }
        repeat(2) {
            session.refreshAsAsked()
            sent += signIns(site)
        }
        assertEquals(listOf(2, 2, 3, 4), sent)
        assertFalse(mark.isSet, "a lost answer is no refusal")
    }

    /** The old password's answer says nothing about the new one, and the refresh goes on with that. */
    @Test
    fun anAnswerAboutAPasswordTheUserHasReplacedIsDropped() = storeTest { scope ->
        val refused = Fixture.text("sign-in-rejected-ajax")
        val signIn = Fixture.text("sign-in")
        val site = accountStub()
        var isSignedIn = false
        val summary = Fixture.text("summary")
        site.on("myAccount/player") { html(if (isSignedIn) summary else signIn) }
        val password = KeptPassword(InMemoryCredentialStore(sampleAccount), mark)
        var sent = 0
        site.on("/ajax/", HttpMethod.Post) {
            sent += 1
            if (sent == 1) {
                password.keep(sampleAccount.copy(password = "a new one"))
                html(refused)
            } else {
                isSignedIn = true
                html("<html></html>")
            }
        }
        val session = AccountSession(liveAccount(site, base, password), scope)
        session.liveStore.refresh()
        assertEquals(2, sent)
        assertFalse(mark.isSet)
        assertNull(session.liveStore.errorMessage.value)
        assertNotNull(session.liveStore.lastRefresh.value)
    }

    @Test
    fun aRefreshWhoseSignInsAnswerIsLostSendsThePasswordTwice() = storeTest { scope ->
        val site = site { throw SocketTimeoutException("timeout") }
        val session = launch(site, scope, readBefore = true)
        session.liveStore.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(2, signIns(site))
    }

    @Test
    fun aLaunchWithAMissingBoonSendsARefusedPasswordOnce() = storeTest { scope ->
        val site = site { html(Fixture.text("sign-in-rejected-ajax")) }
        launch(site, scope, readBefore = true).startBoons()
        testScheduler.advanceUntilIdle()
        assertEquals(1, signIns(site))
    }

    @Test
    fun aLaunchWithAMissingBoonWhoseSignInsAnswerIsLostSendsThePasswordTwice() = storeTest { scope ->
        val site = site { throw SocketTimeoutException("timeout") }
        launch(site, scope, readBefore = true).startBoons()
        testScheduler.advanceUntilIdle()
        assertEquals(2, signIns(site))
    }

    /** What the browser does at a launch without account data (`refreshIfNeverRead`). */
    @Test
    fun aLaunchOfANeverReadAccountSendsARefusedPasswordOnce() = storeTest { scope ->
        val site = site { html(Fixture.text("sign-in-rejected-ajax")) }
        val session = launch(site, scope, readBefore = false)
        session.startBoons()
        session.liveStore.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(1, signIns(site))
    }

    @Test
    fun aLaunchOfANeverReadAccountWhoseSignInsAnswerIsLostSendsThePasswordTwice() = storeTest { scope ->
        val site = site { throw SocketTimeoutException("timeout") }
        val session = launch(site, scope, readBefore = false)
        session.startBoons()
        session.liveStore.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(2, signIns(site))
    }

    private fun TestScope.launch(site: StubHttpClient, scope: CoroutineScope, readBefore: Boolean): AccountSession {
        val repository = InMemoryCharacterRepository()
        if (readBefore) repository.saveSnapshot(SnapshotFactory.snapshot(listOf(missingBoon)))
        val policy = RetryPolicy(retries = 5, step = 1.seconds) { }
        val live = liveAccount(site, base, KeptPassword(credentials, mark), repository, retry = policy)
        return AccountSession(live, scope).also { testScheduler.advanceUntilIdle() }
    }

    private fun site(answerToSignIn: () -> HttpResponse): StubHttpClient {
        val signIn = Fixture.text("sign-in")
        val stub = StubHttpClient()
        stub.on("https://") { html(signIn) }
        stub.on("https://", HttpMethod.Post, answerToSignIn)
        return stub
    }

    private val missingBoon =
        Boon(BoonFields("Sample Hero", "Sample Boon", downloadURL = "https://paizo.com/b?character=c1&reward=r1"))

    private fun signInPages(site: StubHttpClient): Int = site.sentRequests.count { "DirectAction/signIn" in it.url }

    private fun signIns(site: StubHttpClient): Int = site.sentRequests.count { it.method == HttpMethod.Post }
}
