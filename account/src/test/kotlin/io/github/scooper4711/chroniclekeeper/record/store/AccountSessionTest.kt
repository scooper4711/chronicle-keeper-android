package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.catalog.Covers
import io.github.scooper4711.chroniclekeeper.record.catalog.StubSearch
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayError
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** Which account the app shows: the user's own, signed in or not, or the demo. */
class AccountSessionTest {
    @TempDir
    lateinit var base: File

    private val account = Credentials(email = "player@example.com", password = SAMPLE_PASSWORD)

    private fun CoroutineScope.session(
        acceptsSignIn: Boolean = true,
        credentials: InMemoryCredentialStore = InMemoryCredentialStore()
    ): AccountSession = AccountSession(liveAccount(accountStub(acceptsSignIn), base, keptPassword(credentials)), this)

    @Test
    fun startsSignedOutWithoutSavedCredentials() = storeTest { scope ->
        val session = scope.session()
        assertEquals(AccountSession.Mode.SignedOut, session.mode.value)
        assertFalse(session.canRefresh)
    }

    @Test
    fun startsSignedInWithSavedCredentials() = storeTest { scope ->
        val session = scope.session(credentials = InMemoryCredentialStore(account))
        assertEquals(AccountSession.Mode.SignedIn("player@example.com"), session.mode.value)
        assertTrue(session.canRefresh)
    }

    @Test
    fun signingInReadsTheAccount() = storeTest { scope ->
        val credentials = InMemoryCredentialStore()
        val session = scope.session(credentials = credentials)
        session.signIn(account)
        assertEquals(AccountSession.Mode.SignedIn("player@example.com"), session.mode.value)
        assertNull(session.signInError.value)
        assertEquals(9, session.store.value.roster.value.characters.size)
        assertEquals(account, credentials.load())
        assertFalse(session.isSigningIn.value)
    }

    @Test
    fun aRejectedSignInStaysSignedOutAndSaysWhy() = storeTest { scope ->
        val credentials = InMemoryCredentialStore()
        val session = scope.session(acceptsSignIn = false, credentials = credentials)
        session.signIn(account)
        assertEquals(AccountSession.Mode.SignedOut, session.mode.value)
        assertEquals(FailureMessage.text(OrganizedPlayError.SignInRejected("")), session.signInError.value)
        assertTrue(session.signInError.value.orEmpty().contains(FailureMessage.remedy))
        assertNull(credentials.load())
    }

    @Test
    fun aRejectedSignInShowsThePasswordNowhere() = storeTest { scope ->
        val session = scope.session(acceptsSignIn = false)
        session.signIn(account)
        val shown = listOf(
            session.mode.value, session.signInError.value, session.isSigningIn.value, session.store.value,
            session.store.value.errorMessage.value, session.store.value.roster.value, account
        )
        for (value in shown) assertFalse(SAMPLE_PASSWORD in value.toString(), "$value")
    }

    @Test
    fun signingOutForgetsThePasswordAndTheAccount() = storeTest { scope ->
        val credentials = InMemoryCredentialStore()
        val session = scope.session(credentials = credentials)
        session.signIn(account)
        session.signOut()
        assertEquals(AccountSession.Mode.SignedOut, session.mode.value)
        assertNull(credentials.load())
        assertTrue(session.store.value.roster.value.characters.isEmpty())
    }

    /** Sign Out drops paizo.com's session too, so the next sign-in is checked from scratch (#44). */
    @Test
    fun signingOutForgetsPaizosSession() = storeTest { scope ->
        val stub = accountStub()
        val session = AccountSession(liveAccount(stub, base, keptPassword(InMemoryCredentialStore())), scope)
        session.signIn(account)
        val before = stub.forgotten
        session.signOut()
        assertEquals(before + 1, stub.forgotten)
    }

    @Test
    fun theDemoShowsTheDemoAccountAndLeavesAgain() = storeTest { scope ->
        val session = scope.session(credentials = InMemoryCredentialStore(account))
        session.startDemo()
        assertTrue(session.isDemo)
        session.store.value.refresh()
        assertEquals(DemoAccount.characters.size, session.store.value.roster.value.characters.size)
        session.leaveDemo()
        assertEquals(AccountSession.Mode.SignedIn("player@example.com"), session.mode.value)
    }

    @Test
    fun leavingTheDemoWithoutAnAccountShowsSignedOut() = storeTest { scope ->
        val session = scope.session()
        session.leaveDemo()
        assertEquals(AccountSession.Mode.SignedOut, session.mode.value)
        session.startDemo()
        session.leaveDemo()
        assertEquals(AccountSession.Mode.SignedOut, session.mode.value)
    }

    @Test
    fun aRefreshStartsTheBarOver() = storeTest { scope ->
        val credentials = InMemoryCredentialStore(account)
        val progress = RefreshProgress()
        val live = liveAccount(accountStub(), base, keptPassword(credentials), progress = progress)
        val session = AccountSession(live, scope)
        assertSame(progress, session.store.value.refreshProgress.value)
        session.store.value.refresh()
        val first = progress.answered
        assertTrue(first > 0 && progress.expected == first, "$first of ${progress.expected}")
        // The reward lists are read after a refresh, once, and not again until they are old.
        session.store.value.waitForRewards()
        session.store.value.refresh()
        assertEquals(first, progress.answered)
        assertEquals(first, progress.expected)
    }

    @Test
    fun theSessionLooksCoversUpForTheUsersOwnAccount() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveSnapshot(SnapshotFactory.snapshot())
        val live = liveAccount(StubHttpClient(), base, repository = repository)
        val session = AccountSession(live, scope)
        session.startCovers(StubSearch(Covers.catalog))
        assertEquals(Covers.CARNIVAL, session.liveStore.cover(SessionFactory.session()))
    }

    @Test
    fun attemptReturnsTheValueOrShowsTheError() = storeTest { scope ->
        val store = CharacterStore(InMemoryCharacterRepository(), scope, { DemoAccount.snapshot() })
        assertEquals(42, store.attempt { 42 })
        assertNull(store.errorMessage.value)
        assertNull(store.attempt<Int> { throw RepositoryError("Saving the portrait", "disk full") })
        assertEquals("Saving the portrait failed: disk full", store.errorMessage.value)
    }
}
