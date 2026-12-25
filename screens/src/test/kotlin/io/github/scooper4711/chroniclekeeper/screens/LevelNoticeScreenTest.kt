package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.levelnotice.DemoLevelNotice
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** The notice about new levels over the browser: when it shows, and the way to a session's page and back. */
class LevelNoticeScreenTest {
    @TempDir
    lateinit var folder: File

    private val mark = MemoryLevelNoticeMark()
    private val pip = DemoLevelNotice.CHARACTER
    private val another = DemoLevelNotice.snapshot().characters.first { it.number != pip }.number

    /** The app of a player who had the demo's characters before the update. */
    private fun TestScope.updatedApp(
        lane: CoroutineScope,
        account: AccountSnapshot = DemoLevelNotice.snapshot(),
        isSignedIn: Boolean = true,
        selected: String? = null
    ): ScreenFixture {
        val credentials = if (isSignedIn) InMemoryCredentialStore(sampleCredentials) else InMemoryCredentialStore()
        // Signing out removes what was read, so without an account there is nothing.
        val repository = InMemoryCharacterRepository().also { if (isSignedIn) it.saveSnapshot(account) }
        val setup = ScreenFixture.Setup(
            credentials = credentials, repository = repository, selected = selected, levelNoticeMark = mark
        )
        return ScreenFixture(lane, folder, setup).also { testScheduler.advanceUntilIdle() }
    }

    private val ScreenFixture.notice
        get() = app.levelNotice

    private fun TestScope.openTheSession(screens: ScreenFixture) {
        val character = assertNotNull(screens.notice.shown.value).characters.single()
        screens.notice.open(character.id, character.sessions.single().id)
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun itShowsOnceToAPlayerWhoHadAnAccount() = storeTest { lane ->
        val screens = updatedApp(lane)
        assertEquals(listOf(pip), screens.notice.shown.value?.characters?.map { it.id })
        assertFalse(mark.isSet)
        screens.notice.appeared()
        testScheduler.advanceUntilIdle()
        assertTrue(mark.isSet)
        assertNotNull(screens.notice.shown.value)
        screens.notice.done()
        testScheduler.advanceUntilIdle()
        assertNull(screens.notice.shown.value)
        assertNull(updatedApp(lane).notice.shown.value)
    }

    @Test
    fun aRowOpensItsSessionAndBackReturnsToTheListAsItIsByThen() = storeTest { lane ->
        val screens = updatedApp(lane, selected = another)
        openTheSession(screens)
        assertNull(screens.notice.shown.value)
        val page = assertIs<SessionPageState.Details>(screens.browser.characterPage.sessionPage.value).session
        assertEquals(pip, page.characterId)

        screens.browser.characterPage.setCreditTiming(pip, page.sessionId, CreditTiming.WhenPlayed)
        screens.browser.characterPage.closeSession()
        testScheduler.advanceUntilIdle()
        assertEquals(true, screens.notice.shown.value?.isEmpty)
        assertNull(screens.browser.characterPage.sessionPage.value)
        assertEquals(another, screens.browser.sidebar.value.selected)
    }

    @Test
    fun backWithoutAChoiceShowsTheSameList() = storeTest { lane ->
        val screens = updatedApp(lane)
        val before = screens.notice.shown.value
        openTheSession(screens)
        screens.browser.characterPage.closeSession()
        testScheduler.advanceUntilIdle()
        assertEquals(before, screens.notice.shown.value)
        assertNull(screens.browser.sidebar.value.selected)
    }

    @Test
    fun goingToAnotherCharacterEndsTheNotice() = storeTest { lane ->
        val screens = updatedApp(lane)
        openTheSession(screens)
        screens.browser.select(another)
        testScheduler.advanceUntilIdle()
        assertNull(screens.notice.shown.value)
        assertEquals(another, screens.browser.sidebar.value.selected)
        // A session opened by hand afterward goes back to its character, as ever.
        screens.browser.select(pip)
        testScheduler.advanceUntilIdle()
        screens.browser.characterPage.openSession(DemoLevelNotice.session.id)
        testScheduler.advanceUntilIdle()
        screens.browser.characterPage.closeSession()
        testScheduler.advanceUntilIdle()
        assertNull(screens.notice.shown.value)
    }

    @Test
    fun signingOutTakesItAway() = storeTest { lane ->
        val screens = updatedApp(lane)
        screens.app.signOut()
        testScheduler.advanceUntilIdle()
        assertNull(screens.notice.shown.value)
        assertFalse(mark.isSet)
    }

    @Test
    fun aDeviceWithoutAnAccountAtLaunchNeverShowsIt() = storeTest { lane ->
        val screens = updatedApp(lane, isSignedIn = false)
        assertNull(screens.notice.shown.value)
        assertFalse(mark.isSet)
        screens.session.signIn(sampleCredentials)
        testScheduler.advanceUntilIdle()
        assertIs<AccountState.SignedIn>(screens.app.account.value)
        assertNull(screens.notice.shown.value)
        assertTrue(mark.isSet)
    }

    @Test
    fun theDemoShowsItOnlyWhenAskedAndLeavesTheMark() = storeTest { lane ->
        val screens = updatedApp(lane, isSignedIn = false)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertNull(screens.notice.shown.value)
        screens.app.leaveDemo()
        screens.app.startDemoWithLevelNotice()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(pip), screens.notice.shown.value?.characters?.map { it.id })
        screens.notice.appeared()
        testScheduler.advanceUntilIdle()
        assertFalse(mark.isSet)
    }
}
