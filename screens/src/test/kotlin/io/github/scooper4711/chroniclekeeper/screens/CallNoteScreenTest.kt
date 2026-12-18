package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.InMemoryCredentialStore
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.store.HeldHttpClient
import io.github.scooper4711.chroniclekeeper.record.store.accountStub
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import org.junit.jupiter.api.io.TempDir

/**
 * The status bar and the sign-in screen say what the calls to paizo.com wait on, so a slow paizo.com doesn't look like
 * a hung app (#158). A held answer outlasts the client's slow-answer watch on the test's clock.
 */
class CallNoteScreenTest {
    @TempDir
    lateinit var base: File

    @Test
    fun aReadingSaysWhatItWaitsOnAndStopsWhenTheAnswerComes() = storeTest { lane ->
        val holding = HoldingHttpClient(accountStub(), "myAccount/player")
        holding.hold()
        val progress = RefreshProgress()
        val setup = ScreenFixture.Setup(
            http = holding, credentials = InMemoryCredentialStore(sampleCredentials), progress = progress
        )
        val screens = ScreenFixture(lane, base, setup)
        testScheduler.advanceUntilIdle()
        assertEquals(SLOW, assertIs<StatusLine.Reading>(screens.browser.status.value).note)
        holding.release()
        testScheduler.advanceUntilIdle()
        assertNull(progress.note)
        assertIs<StatusLine.Read>(screens.browser.status.value)
    }

    @Test
    fun boonDownloadsSayWhatTheyWaitOn() = storeTest { lane ->
        val holding = HoldingHttpClient(accountStub(), "downloadBoonPDF")
        holding.hold()
        val progress = RefreshProgress()
        val setup = ScreenFixture.Setup(
            http = holding, credentials = InMemoryCredentialStore(sampleCredentials), progress = progress
        )
        val screens = ScreenFixture(lane, base, setup)
        screens.app.appeared()
        testScheduler.advanceUntilIdle()
        val status = assertIs<StatusLine.DownloadingBoons>(screens.browser.status.value)
        assertEquals(SLOW, status.note)
        holding.release()
        testScheduler.advanceUntilIdle()
        assertNull(progress.note)
    }

    @Test
    fun theSignInScreenSaysWhatTheSignInWaitsOn() = storeTest { lane ->
        val held = HeldHttpClient(accountStub(), "DirectAction/signIn")
        val progress = RefreshProgress()
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = held, progress = progress))
        screens.signIn.typeEmail(sampleCredentials.email)
        screens.signIn.typePassword(sampleCredentials.password)
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(SLOW, screens.signIn.state.value.note)
        held.gate.open()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedIn(sampleCredentials.email), screens.app.account.value)
        assertNull(screens.signIn.state.value.note)
    }

    /** The sign-in screen shows a note only while it signs in: the bar's notes of a refresh are not its own. */
    @Test
    fun theSignInScreenShowsNoNoteWhileNotSigningIn() = storeTest { lane ->
        val progress = RefreshProgress()
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(progress = progress))
        testScheduler.advanceUntilIdle()
        progress.note(SLOW)
        testScheduler.advanceUntilIdle()
        assertNull(screens.signIn.state.value.note)
    }

    private companion object {
        /** The client's note for an answer slower than 5 seconds (`CallNote.SLOW`, which is internal to record). */
        const val SLOW = "Waiting for paizo.com, which is slow to answer\u2026"
    }
}
