package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.CredentialStore
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.launch
import org.junit.jupiter.api.io.TempDir

/**
 * The races of signing in, signing out and the demo, which the Swift's suites leave to `@MainActor`, and the
 * libraries the session starts.
 */
class AccountSessionRaceTest {
    @TempDir
    lateinit var base: File

    private val first = Credentials(email = "player@example.com", password = SAMPLE_PASSWORD)
    private val second = Credentials(email = "other@example.com", password = "another-sample-password")

    @Test
    fun signingInAgainWhileTheOldRefreshStillReadsReadsTheNewAccount() = storeTest { scope ->
        val repository = CountingRepository()
        val http = HeldHttpClient(accountStub(), "myAccount/allsessions")
        val session = AccountSession(liveAccount(http, base, repository = repository), scope)
        val signingIn = scope.launch { session.signIn(first) }
        testScheduler.runCurrent()
        assertTrue(session.liveStore.isRefreshing.value)
        session.signOut()
        session.signIn(second)
        signingIn.join()

        assertEquals(AccountSession.Mode.SignedIn("other@example.com"), session.mode.value)
        assertEquals(9, session.store.value.roster.value.characters.size)
        assertFalse(session.liveStore.isRefreshing.value)
        assertFalse(session.isSigningIn.value)
        assertNull(session.liveStore.errorMessage.value)
        assertNull(session.signInError.value)
        // Only the second sign-in's account was saved: the first one's fetch was canceled with its refresh.
        http.gate.open()
        testScheduler.advanceUntilIdle()
        assertEquals(1, repository.snapshotSaves)
    }

    @Test
    fun signingOutDuringTheDemosJobKeepsTheSignedOutAccount() = storeTest { scope ->
        val session = AccountSession(liveAccount(accountStub(), base), scope)
        session.startDemo()
        val demo = session.store.value
        session.signOut()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountSession.Mode.SignedOut, session.mode.value)
        assertSame(session.liveStore, session.store.value)
        assertTrue(session.liveStore.roster.value.characters.isEmpty())
        assertTrue(session.liveStore.chronicleFiles.value.isEmpty())
        // The demo's own store went on with its work, which nobody shows.
        assertEquals(DemoAccount.characters.size, demo.roster.value.characters.size)
    }

    @Test
    fun leavingTheDemoReturnsToTheSignedInAccountWithoutARefresh() = storeTest { scope ->
        val stub = accountStub()
        val credentials = InMemoryCredentialStore(first)
        val session = AccountSession(liveAccount(stub, base, keptPassword(credentials)), scope)
        session.startDemo()
        testScheduler.advanceUntilIdle()
        val asked = stub.sentRequests.size
        session.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(asked, stub.sentRequests.size)
        assertEquals(AccountSession.Mode.SignedIn("player@example.com"), session.mode.value)
        assertSame(session.liveStore, session.store.value)
        assertFalse(session.isDemo)
    }

    @Test
    fun theDemoHasItsBoonsAndSheetsInTheTemporaryFolder() = storeTest { scope ->
        val session = AccountSession(liveAccount(accountStub(), base), scope)
        File(base, "Demo Chronicles/left over").apply { parentFile.mkdirs() }.writeText("an earlier demo's")
        session.startDemo()
        testScheduler.advanceUntilIdle()
        val demo = session.store.value
        assertEquals(2, demo.chronicleFiles.value.size)
        assertEquals("Morrow Ashgrove.pdf", demo.characterSheetFiles.value["${DemoAccount.PLAYER_NUMBER}-2003"]?.name)
        assertEquals(3, demo.boonFiles.value.size)
        assertFalse(File(base, "Demo Chronicles/left over").exists())
        assertTrue(File(base, "Demo Boons").isDirectory)
    }

    @Test
    fun theLibrariesGoInTheTemporaryFolderWithoutARepositoryFolder() = storeTest { scope ->
        val session = AccountSession(liveAccount(accountStub(), base), scope)
        session.startChronicles()
        session.startBoons()
        val chronicles = assertNotNull(session.liveStore.chronicleLibrary.value)
        val boons = assertNotNull(session.liveStore.boonDownloads.value)
        assertEquals(File(base, "Chronicles"), chronicles.folder)
        assertEquals(File(base, "Boons"), boons.library.folder)
        session.startChronicles()
        session.startBoons()
        assertSame(chronicles, session.liveStore.chronicleLibrary.value)
        assertSame(boons, session.liveStore.boonDownloads.value)
        session.lookForChronicleFiles()
        assertTrue(session.liveStore.chronicleFiles.value.isEmpty())
    }

    @Test
    fun aPasswordThatCantBeForgottenKeepsTheAccountAndSaysWhy() = storeTest { scope ->
        val credentials = object : CredentialStore {
            override fun load(): Credentials? = first

            override fun save(credentials: Credentials) = Unit

            override fun delete() = throw RepositoryError("Forgetting the password", "the store is locked")
        }
        val session = AccountSession(liveAccount(accountStub(), base, keptPassword(credentials)), scope)
        session.signOut()
        assertEquals(
            "Forgetting the password failed: the store is locked", session.store.value.errorMessage.value
        )
        assertEquals(AccountSession.Mode.SignedIn(first.email), session.mode.value)
        assertSame(session.liveStore, session.store.value)
    }
}
