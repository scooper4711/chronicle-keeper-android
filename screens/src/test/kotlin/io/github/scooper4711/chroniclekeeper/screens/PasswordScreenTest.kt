package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.SAMPLE_PASSWORD
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.accounts.InMemoryRefusalMark
import io.github.scooper4711.tabletopkit.accounts.KeptPasswordError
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

/**
 * Update Password on a made-up site that knows one right password: what is sent, what is kept, and when the status bar
 * offers it.
 */
class PasswordScreenTest {
    @TempDir
    lateinit var base: File

    private val site = PasswordSite(right = NEW_PASSWORD)

    /** What the device keeps from one launch to the next. */
    private val credentials = InMemoryCredentialStore(sampleCredentials)
    private val mark = InMemoryRefusalMark()
    private val repository = InMemoryCharacterRepository()

    @Test
    fun theBarOffersItAfterTheFirstRefusal() = storeTest { lane ->
        val screens = refused(lane)
        val status = assertIs<StatusLine.PasswordRefused>(screens.browser.status.value)
        assertEquals(screens.session.liveStore.errorMessage.value, status.message)
        assertEquals("player@example.com", screens.password.email.value)
    }

    /** After a restart nothing was asked yet, so the bar has words of its own, and paizo.com isn't asked. */
    @Test
    fun theBarOffersItAfterARestart() = storeTest { lane ->
        refusedAfterARead(lane)
        val sent = site.passwords.size
        val screens = launch(lane)
        assertNull(screens.session.liveStore.errorMessage.value)
        assertEquals(
            StatusLine.PasswordRefused(FailureMessage.text(KeptPasswordError.Refused())), screens.browser.status.value
        )
        assertEquals(sent, site.passwords.size)
    }

    @Test
    fun theDemoSaysNothingOfIt() = storeTest { lane ->
        val screens = refused(lane)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertIs<StatusLine.Read>(screens.browser.status.value)
        assertEquals("", screens.password.email.value)
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertIs<StatusLine.PasswordRefused>(screens.browser.status.value)
    }

    /** The right one: sent once with the kept account's email, the line goes, and the account is read by itself. */
    @Test
    fun theRightPasswordIsKeptAndTheAccountRead() = storeTest { lane ->
        val screens = refused(lane)
        site.passwords.clear()
        submit(screens, NEW_PASSWORD)
        // Once to check it, and once for the read's own session (#147).
        assertEquals(List(2) { NEW_PASSWORD }, site.passwords)
        assertEquals(setOf("player@example.com"), site.emails.toSet())
        assertEquals(Credentials("player@example.com", NEW_PASSWORD), credentials.load())
        assertFalse(mark.isSet)
        assertIs<StatusLine.Read>(screens.browser.status.value)
        assertEquals("", screens.password.password.value)
        assertEquals(SignInState(), screens.password.state.value)
    }

    /** What was read stays on the screen while the new password is checked, and after it. */
    @Test
    fun theRecordStays() = storeTest { lane ->
        val screens = refusedAfterARead(lane)
        assertEquals(9, charactersOf(screens))
        site.hold()
        submit(screens, NEW_PASSWORD)
        assertTrue(screens.password.state.value.isSigningIn)
        assertEquals(9, charactersOf(screens))
        site.release()
        testScheduler.advanceUntilIdle()
        assertEquals(9, charactersOf(screens))
        assertIs<StatusLine.Read>(screens.browser.status.value)
    }

    /** A wrong one goes out once for each press, the same one too, and changes nothing that is kept. */
    @Test
    fun aWrongPasswordGoesOutOncePerPress() = storeTest { lane ->
        val screens = refused(lane)
        site.passwords.clear()
        submit(screens, "wrong")
        assertEquals(listOf("wrong"), site.passwords)
        assertNotNull(screens.password.state.value.error)
        assertTrue(screens.password.state.value.canSignIn)
        screens.password.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("wrong", "wrong"), site.passwords)
        assertEquals(sampleCredentials, credentials.load())
        assertTrue(mark.isSet)
        assertIs<StatusLine.PasswordRefused>(screens.browser.status.value)
    }

    @Test
    fun twoQuickPressesSendItOnce() = storeTest { lane ->
        val screens = refused(lane)
        site.passwords.clear()
        screens.password.typePassword("wrong")
        screens.password.submit()
        screens.password.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("wrong"), site.passwords)
    }

    @Test
    fun aLostAnswerIsNotAskedAgain() = storeTest { lane ->
        val screens = refused(lane)
        site.passwords.clear()
        site.losesAnswers = true
        submit(screens, NEW_PASSWORD)
        assertEquals(listOf(NEW_PASSWORD), site.passwords)
        assertNotNull(screens.password.state.value.error)
        assertEquals(sampleCredentials, credentials.load())
        assertTrue(mark.isSet)
    }

    /** Closed while paizo.com is asked: nothing is kept, and the dialog opens empty the next time. */
    @Test
    fun closingItDuringTheCheckKeepsNothing() = storeTest { lane ->
        val screens = refused(lane)
        site.hold()
        submit(screens, NEW_PASSWORD)
        screens.password.close()
        site.release()
        testScheduler.advanceUntilIdle()
        assertEquals(sampleCredentials, credentials.load())
        assertTrue(mark.isSet)
        assertEquals("", screens.password.password.value)
        assertEquals(SignInState(), screens.password.state.value)
        assertIs<StatusLine.PasswordRefused>(screens.browser.status.value)
    }

    /** Its failure isn't left for the sign-in screen, which shows the same session's. */
    @Test
    fun aFailureIsForgottenWhenItCloses() = storeTest { lane ->
        val screens = refused(lane)
        submit(screens, "wrong")
        screens.password.close()
        screens.app.signOut()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedOut, screens.app.account.value)
        assertNull(screens.signIn.state.value.error)
    }

    @Test
    fun anEmptyPasswordAsksNobody() = storeTest { lane ->
        val screens = refused(lane)
        site.passwords.clear()
        submit(screens, "")
        assertFalse(screens.password.state.value.canSignIn)
        assertEquals(emptyList(), site.passwords)
    }

    /** The kept password is refused at the first read. */
    private fun TestScope.refused(lane: CoroutineScope): ScreenFixture = launch(lane).also {
        assertTrue(mark.isSet)
    }

    /** The account was read, and then its password was changed on paizo.com. */
    private fun TestScope.refusedAfterARead(lane: CoroutineScope): ScreenFixture {
        site.right = SAMPLE_PASSWORD
        val screens = launch(lane)
        site.right = NEW_PASSWORD
        site.signOut()
        screens.browser.refresh()
        testScheduler.advanceUntilIdle()
        assertTrue(mark.isSet)
        return screens
    }

    private fun TestScope.launch(lane: CoroutineScope): ScreenFixture {
        val setup =
            ScreenFixture.Setup(http = site.http, credentials = credentials, repository = repository, mark = mark)
        return ScreenFixture(lane, base, setup).also { testScheduler.advanceUntilIdle() }
    }

    private fun TestScope.submit(screens: ScreenFixture, password: String) {
        screens.password.typePassword(password)
        screens.password.submit()
        testScheduler.advanceUntilIdle()
    }

    private fun charactersOf(screens: ScreenFixture) =
        screens.browser.sidebar.value.sections.sumOf { it.rows.size }

    private companion object {
        const val NEW_PASSWORD = "a new sample password"
    }
}
