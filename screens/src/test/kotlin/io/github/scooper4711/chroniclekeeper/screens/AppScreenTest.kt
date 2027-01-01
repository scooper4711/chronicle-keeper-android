package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** Which account the app shows, and what starts with it. */
class AppScreenTest {
    @TempDir
    lateinit var base: File

    @Test
    fun isLoadingUntilTheSessionIsMadeAndActsAfterward() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        assertEquals(AccountState.Loading, screens.app.account.value)
        screens.app.startDemo()
        assertEquals(AccountState.Loading, screens.app.account.value)
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.Demo, screens.app.account.value)
    }

    @Test
    fun aSessionThatCantBeMadeIsUnavailable() = storeTest { lane ->
        val failure = IOException("The disk is full")
        val places = PortraitPlaces(PortraitStore.under(base), PortraitStore(File(base, DEMO_PORTRAITS))) { null }
        val app = AppScreen(lane, { throw failure }, places, MemoryLevelNoticeMark())
        app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.Unavailable(FailureMessage.text(failure)), app.account.value)
        assertEquals(SignInState(), app.signIn.state.value)
        assertEquals(StatusLine.Quiet, app.browser.status.value)
    }

    @Test
    fun signedOutShowsTheSignInScreen() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedOut, screens.app.account.value)
        assertEquals(SignInState(), screens.signIn.state.value)
        assertTrue(screens.signIn.state.value.areFieldsEnabled)
    }

    @Test
    fun savedCredentialsShowTheirAccount() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup())
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedIn("player@example.com"), screens.app.account.value)
        assertEquals(AccountMenuItem.SignOut, screens.browser.accountMenu.value)
    }

    @Test
    fun leavingTheDemoReturnsToTheUsersOwnAccount() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup())
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.Demo, screens.app.account.value)
        assertTrue(screens.browser.isDemo.value)
        assertEquals(AccountMenuItem.LeaveDemo, screens.browser.accountMenu.value)
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedIn("player@example.com"), screens.app.account.value)
        assertEquals(false, screens.browser.isDemo.value)
        assertEquals(AccountMenuItem.SignOut, screens.browser.accountMenu.value)
    }

    @Test
    fun signingOutShowsTheSignInScreenAgain() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, signedInSetup())
        testScheduler.advanceUntilIdle()
        screens.app.signOut()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedOut, screens.app.account.value)
        assertEquals(DetailState.Empty(BrowserText.NO_CHARACTERS), screens.browser.detail.value)
    }

    @Test
    fun appearingTwiceStartsBoonsAndChroniclesOnce() = storeTest { lane ->
        val repository = FolderCountingRepository()
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(repository = repository))
        testScheduler.advanceUntilIdle()
        val before = repository.folderReads
        screens.app.appeared()
        testScheduler.advanceUntilIdle()
        val afterFirst = repository.folderReads
        // `startBoons` and `startChronicles` each ask the repository for its folder once.
        assertEquals(before + 2, afterFirst)
        assertNotNull(screens.session.liveStore.boonDownloads.value)
        assertNotNull(screens.session.liveStore.chronicleLibrary.value)
        screens.app.appeared()
        testScheduler.advanceUntilIdle()
        assertEquals(afterFirst, repository.folderReads)
    }

    @Test
    fun resumingLooksForChronicleFilesAgain() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        val demo = screens.session.store.value
        assertTrue(demo.chronicleFiles.value.isNotEmpty())
        demo.chronicleFiles.value.values.forEach { it.delete() }
        screens.app.resumed()
        testScheduler.advanceUntilIdle()
        assertEquals(emptyMap(), demo.chronicleFiles.value)
    }

    /** Counts how often the session asks for the repository's folder, which it does when it starts a library. */
    private class FolderCountingRepository(
        private val inner: CharacterRepository = InMemoryCharacterRepository()
    ) : CharacterRepository by inner {
        var folderReads = 0
            private set

        override val folder: File?
            get() {
                folderReads += 1
                return inner.folder
            }
    }}
