package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.HttpResponse
import io.github.scooper4711.chroniclekeeper.record.networking.InMemoryCredentialStore
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.store.accountStub
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** The status bar's account of reading paizo.com, in the order the Swift's `StatusText` asks. */
class StatusLineTest {
    @TempDir
    lateinit var base: File

    @Test
    fun isQuietBeforeAnyRead() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        testScheduler.advanceUntilIdle()
        assertEquals(StatusLine.Quiet, screens.browser.status.value)
    }

    @Test
    fun readingComesBeforeAFailureAndAFailureBeforeTheLastRead() = storeTest { lane ->
        val stub = accountStub()
        val holding = HoldingHttpClient(stub, "myAccount/player")
        val progress = RefreshProgress()
        val setup = ScreenFixture.Setup(
            http = holding, credentials = InMemoryCredentialStore(sampleCredentials), progress = progress
        )
        val screens = ScreenFixture(lane, base, setup)
        testScheduler.advanceUntilIdle()
        val store = screens.session.liveStore
        assertEquals(StatusLine.Read(assertNotNull(store.lastRefresh.value)), screens.browser.status.value)
        stub.on("myAccount/player") { HttpResponse(ByteArray(0), statusCode = 500) }
        screens.browser.refresh()
        testScheduler.advanceUntilIdle()
        assertNotNull(store.lastRefresh.value)
        assertEquals(StatusLine.Failed(assertNotNull(store.errorMessage.value)), screens.browser.status.value)
        holding.hold()
        screens.browser.refresh()
        testScheduler.advanceUntilIdle()
        assertNotNull(store.errorMessage.value)
        assertTrue(progress.expected > 0)
        // The held answer outlasts the slow-answer watch on the test's clock, so the bar says what it waits on.
        val reading = StatusLine.Reading(progress.answered, progress.expected, progress.note)
        assertEquals(reading, screens.browser.status.value)
        holding.release()
        testScheduler.advanceUntilIdle()
        assertIs<StatusLine.Failed>(screens.browser.status.value)
    }

    @Test
    fun showsTheBoonDownloadsAfterARefresh() = storeTest { lane ->
        val holding = HoldingHttpClient(accountStub(), "downloadBoonPDF")
        holding.hold()
        val screens = ScreenFixture(lane, base, signedInSetup(holding))
        screens.app.appeared()
        testScheduler.advanceUntilIdle()
        val status = assertIs<StatusLine.DownloadingBoons>(screens.browser.status.value)
        assertEquals(0, status.done)
        assertTrue(status.total > 0)
        holding.release()
        testScheduler.advanceUntilIdle()
        // The stub has no PDFs to hand over, so what the bar says next is the downloads' failure.
        assertIs<StatusLine.Failed>(screens.browser.status.value)
    }

    @Test
    fun theDemoReadsWithASpinner() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        // The demo has no progress to tell: its refresh shows a spinner.
        assertNull(screens.session.store.value.refreshProgress.value)
        assertIs<StatusLine.Read>(screens.browser.status.value)
    }

    @Test
    fun aReadingHasAFractionOnlyOnceRequestsAreExpected() {
        assertNull(StatusLine.Reading(answered = 0, expected = 0).fraction)
        assertEquals(0.25, StatusLine.Reading(answered = 1, expected = 4).fraction)
        assertEquals(1.0, StatusLine.Reading(answered = 5, expected = 4).fraction)
    }

    @Test
    fun boonDownloadsCountWithoutDividingByZero() {
        assertEquals(0.25, StatusLine.DownloadingBoons(done = 3, total = 12).fraction)
        assertEquals(0.0, StatusLine.DownloadingBoons(done = 0, total = 0).fraction)
    }
}
