package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.StubHttpClient
import io.github.scooper4711.chroniclekeeper.record.store.HeldHttpClient
import io.github.scooper4711.chroniclekeeper.record.store.SAMPLE_PASSWORD
import io.github.scooper4711.chroniclekeeper.record.store.accountStub
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** The sign-in screen: when it can sign in, what a sign-in leaves, and where the password never shows. */
class SignInScreenTest {
    @TempDir
    lateinit var base: File

    @Test
    fun canSignInOnlyWithBothFieldsFilledIn() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        val cases = listOf(
            Triple("", SAMPLE_PASSWORD, false),
            Triple(" \t ", SAMPLE_PASSWORD, false),
            Triple("player@example.com", "", false),
            Triple(" player@example.com ", SAMPLE_PASSWORD, true)
        )
        for ((email, password, canSignIn) in cases) {
            screens.signIn.typeEmail(email)
            screens.signIn.typePassword(password)
            testScheduler.advanceUntilIdle()
            val case = "\"$email\" with a password: ${password.isNotEmpty()}"
            assertEquals(canSignIn, screens.signIn.state.value.canSignIn, case)
        }
    }

    @Test
    fun cannotSignInWhileSigningIn() = storeTest { lane ->
        val held = HeldHttpClient(accountStub(), "DirectAction/signIn")
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = held))
        type(screens)
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(SignInState(isSigningIn = true, error = null, canSignIn = false), screens.signIn.state.value)
        assertFalse(screens.signIn.state.value.areFieldsEnabled)
        assertNoPassword(screens)
        held.gate.open()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedIn("player@example.com"), screens.app.account.value)
    }

    /** The demo waits for the sign-in, whose answer would otherwise keep the password and leave the demo. */
    @Test
    fun theDemoCannotStartWhileSigningIn() = storeTest { lane ->
        val held = HeldHttpClient(accountStub(), "DirectAction/signIn")
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = held))
        type(screens)
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertFalse(screens.signIn.state.value.canTryTheDemo)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedOut, screens.app.account.value)
        held.gate.open()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedIn("player@example.com"), screens.app.account.value)
        assertTrue(screens.signIn.state.value.canTryTheDemo)
    }

    @Test
    fun aRejectedSignInShowsItsMessageAndKeepsThePassword() = storeTest { lane ->
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = accountStub(acceptsSignIn = false)))
        type(screens)
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedOut, screens.app.account.value)
        val state = screens.signIn.state.value
        assertEquals(screens.session.signInError.value, state.error)
        assertNotNull(state.error)
        assertTrue(state.canSignIn)
        assertEquals(SAMPLE_PASSWORD, screens.signIn.password.value)
        assertEquals("player@example.com", screens.signIn.email.value)
        assertNoPassword(screens)
    }

    @Test
    fun anAcceptedSignInClearsThePasswordAndShowsTheRoster() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        screens.signIn.typeEmail(" player@example.com\t")
        screens.signIn.typePassword(SAMPLE_PASSWORD)
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedIn("player@example.com"), screens.app.account.value)
        assertEquals("", screens.signIn.password.value)
        assertEquals(SignInState(), screens.signIn.state.value)
        // The fixtures' account has 9 characters.
        assertEquals(9, screens.browser.sidebar.value.sections.sumOf { it.rows.size })
        assertNoPassword(screens)
    }

    @Test
    fun submittingIncompleteFieldsAsksNobody() = storeTest { lane ->
        val stub = StubHttpClient()
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = stub))
        screens.signIn.typeEmail("player@example.com")
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(emptyList(), stub.sentRequests)
        assertEquals(AccountState.SignedOut, screens.app.account.value)
    }

    @Test
    fun theDemoClearsTheFields() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        type(screens)
        testScheduler.advanceUntilIdle()
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        assertEquals("", screens.signIn.password.value)
        assertEquals("", screens.signIn.email.value)
        assertNoPassword(screens)
    }

    @Test
    fun typingAfterAnAcceptedSignInIsDropped() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        type(screens)
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(AccountState.SignedIn("player@example.com"), screens.app.account.value)
        type(screens)
        assertEquals("", screens.signIn.password.value)
        assertEquals("", screens.signIn.email.value)
    }

    @Test
    fun theFieldsTakeTypingAgainWhenTheSignInScreenComesBack() = storeTest { lane ->
        val screens = ScreenFixture(lane, base)
        testScheduler.advanceUntilIdle()
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        type(screens)
        assertEquals("", screens.signIn.password.value)
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        assertEquals("", screens.signIn.password.value, "nothing typed meanwhile comes back")
        type(screens)
        assertEquals(SAMPLE_PASSWORD, screens.signIn.password.value)
    }

    @Test
    fun aSecondSubmitWhileTheFirstRunsSignsInOnce() = storeTest { lane ->
        val stub = accountStub()
        val held = HeldHttpClient(stub, "DirectAction/signIn")
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = held))
        type(screens)
        screens.signIn.submit()
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        held.gate.open()
        testScheduler.advanceUntilIdle()
        assertEquals(1, stub.sentRequests.count { "DirectAction/signIn" in it.url })
        assertEquals(AccountState.SignedIn("player@example.com"), screens.app.account.value)
    }

    @Test
    fun aRejectedSignInCanBeSubmittedAgain() = storeTest { lane ->
        val stub = accountStub(acceptsSignIn = false)
        val screens = ScreenFixture(lane, base, ScreenFixture.Setup(http = stub))
        type(screens)
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        screens.signIn.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(2, stub.sentRequests.count { "DirectAction/signIn" in it.url })
    }

    private fun type(screens: ScreenFixture) {
        screens.signIn.typeEmail("player@example.com")
        screens.signIn.typePassword(SAMPLE_PASSWORD)
    }

    /** No value the screens show holds the password, also in its `toString`. */
    private fun assertNoPassword(screens: ScreenFixture) {
        for (value in screens.shown) assertFalse(SAMPLE_PASSWORD in value.toString(), "$value")
    }
}
