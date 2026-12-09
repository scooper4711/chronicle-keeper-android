package io.github.scooper4711.chroniclekeeper.record.networking

import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The port's own tests of the account, its store and the connection failures the real client will throw. */
class CredentialsTest {
    private val account = Credentials(email = "player@example.com", password = "correct horse")

    @Test
    fun theAccountNeverPrintsItself() {
        val printed = listOf(account.toString(), "$account", listOf(account).toString(), Pair(account, 1).toString())
        for (text in printed) {
            assertFalse("player" in text || "example" in text || "correct" in text || "horse" in text, text)
        }
        assertEquals("Credentials(hidden)", account.toString())
    }

    @Test
    fun anAccountIsCompleteWithBothParts() {
        assertTrue(account.isComplete)
        assertFalse(account.copy(email = "").isComplete)
        assertFalse(account.copy(password = "").isComplete)
        assertEquals(Credentials("player@example.com", "correct horse"), account)
        assertNotEquals(account.copy(password = "other"), account)
    }

    @Test
    fun theStoreInMemoryKeepsAndForgets() {
        val store = InMemoryCredentialStore()
        assertNull(store.load())
        store.save(account)
        assertEquals(account, store.load())
        store.delete()
        assertNull(store.load())
        assertEquals(account, InMemoryCredentialStore(account).load())
    }

    @Test
    fun eachJavaFailureHasItsConnectionCode() {
        val cases = listOf<Pair<IOException, ConnectionError.Code>>(
            UnknownHostException("paizo.com") to ConnectionError.Code.CannotFindHost,
            SocketTimeoutException() to ConnectionError.Code.TimedOut,
            InterruptedIOException("timeout") to ConnectionError.Code.TimedOut,
            ConnectException() to ConnectionError.Code.CannotConnectToHost,
            NoRouteToHostException() to ConnectionError.Code.CannotConnectToHost,
            SSLHandshakeException("bad") to ConnectionError.Code.SecureConnectionFailed,
            MalformedURLException() to ConnectionError.Code.BadUrl,
            SocketException("reset") to ConnectionError.Code.NetworkConnectionLost,
            EOFException() to ConnectionError.Code.NetworkConnectionLost,
            IOException("other") to ConnectionError.Code.Other
        )
        for ((failure, code) in cases) {
            val error = ConnectionError.from(failure)
            assertEquals(code, error.code, "$failure")
            assertEquals(code.description, error.message)
            assertNull(error.cause, "the library's exception isn't kept")
        }
    }

    @Test
    fun aConnectionErrorStaysAsItIs() {
        val offline = ConnectionError(ConnectionError.Code.NotConnectedToInternet)
        assertSame(offline, ConnectionError.from(offline))
        assertEquals(ConnectionError(ConnectionError.Code.NotConnectedToInternet), offline)
        assertEquals(ConnectionError(ConnectionError.Code.NotConnectedToInternet).hashCode(), offline.hashCode())
        assertNotEquals<Any>(ConnectionError(ConnectionError.Code.TimedOut), offline)
        assertEquals("ConnectionError(NotConnectedToInternet)", offline.toString())
    }

    @Test
    fun theErrorsWithoutDataAreEqualToEachOther() {
        assertEquals(OrganizedPlayError.NoCredentials(), OrganizedPlayError.NoCredentials())
        assertEquals(OrganizedPlayError.NoCredentials().hashCode(), OrganizedPlayError.NoCredentials().hashCode())
        assertEquals(OrganizedPlayError.SignInPageMissing(), OrganizedPlayError.SignInPageMissing())
        assertEquals(
            OrganizedPlayError.SignInPageMissing().hashCode(),
            OrganizedPlayError.SignInPageMissing().hashCode()
        )
        assertNotEquals<Any>(OrganizedPlayError.NoCredentials(), OrganizedPlayError.SignInPageMissing())
    }

    @Test
    fun eachErrorSaysWhatTheSwiftSays() {
        val expected = mapOf(
            OrganizedPlayError.Http("Reading the Summary tab", 503) to
                "Reading the Summary tab failed: paizo.com answered with HTTP 503.",
            OrganizedPlayError.SignInRejected("No.") to "paizo.com didn't accept the sign-in: \u201CNo.\u201D",
            OrganizedPlayError.SignInRejected("") to "paizo.com didn't accept the email address and password.",
            OrganizedPlayError.SignInChanged("a new flow") to "Signing in to paizo.com failed: a new flow.",
            OrganizedPlayError.NoCredentials() to "Sign in to paizo.com first.",
            OrganizedPlayError.IncompletePaging(50, 77) to
                "Reading the Sessions tab stopped after 50 of 77 sessions.",
            OrganizedPlayError.UnexpectedPage("Reading the Boons tab") to
                "Reading the Boons tab failed: paizo.com showed a page the app doesn't recognize.",
            OrganizedPlayError.SignInPageMissing() to
                "Opening the sign-in page failed: paizo.com sent a page without its sign-in form."
        )
        for ((error, message) in expected) {
            assertEquals(message, error.message)
        }
    }
}
