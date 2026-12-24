package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.networking.HttpMethod
import io.github.scooper4711.chroniclekeeper.record.networking.HttpResponse
import io.github.scooper4711.chroniclekeeper.record.networking.InMemoryCredentialStore
import io.github.scooper4711.chroniclekeeper.record.networking.RetryPolicy
import io.github.scooper4711.chroniclekeeper.record.networking.StubHttpClient
import io.github.scooper4711.chroniclekeeper.record.networking.html
import io.github.scooper4711.chroniclekeeper.record.networking.sampleAccount
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.io.File
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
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

    @Test
    fun aRefreshSendsARefusedPasswordOnce() = storeTest { scope ->
        val site = site { html(Fixture.text("sign-in-rejected-ajax")) }
        val session = launch(site, scope, readBefore = true)
        session.liveStore.refresh()
        testScheduler.advanceUntilIdle()
        assertEquals(1, signIns(site))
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
        val live = liveAccount(site, base, InMemoryCredentialStore(sampleAccount), repository, retry = policy)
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

    private fun signIns(site: StubHttpClient): Int = site.sentRequests.count { it.method == HttpMethod.Post }
}
