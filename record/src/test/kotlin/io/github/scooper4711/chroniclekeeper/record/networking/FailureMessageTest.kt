package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import io.github.scooper4711.tabletopkit.accounts.KeptPasswordError
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FailureMessageTest {
    @Test
    fun siteChangesSayToTryAgainThenWhereToFindAnUpdate() {
        val errors = listOf<Throwable>(
            ParsingError("Reading the Summary tab", "there is no character table"),
            OrganizedPlayError.SignInChanged("a new flow"),
            OrganizedPlayError.UnexpectedPage("Reading the Sessions tab"),
            OrganizedPlayError.IncompletePaging(read = 50, total = 77),
            HttpStatusError("Reading the Summary tab", 404),
            HttpStatusError("Reading the Summary tab", 410)
        )
        for (error in errors) {
            assertTrue(FailureMessage.isSiteChange(error), "$error")
            val text = FailureMessage.text(error)
            assertTrue(text.startsWith("Chronicle Keeper couldn't read paizo.com"), "$error")
            assertTrue(
                text.contains("try again in a few minutes. If it keeps happening, Paizo's website may have changed."),
                "$error"
            )
            assertTrue(text.endsWith(FailureMessage.remedy), "$error")
        }
    }

    @Test
    fun aSiteChangeKeepsWhatFailed() {
        val error = ParsingError("Reading the Summary tab", "there is no character table")
        assertTrue(FailureMessage.text(error).contains("Reading the Summary tab failed: there is no character table"))
    }

    @Test
    fun aRefusalWithoutAReasonMentionsBothCauses() {
        val text = FailureMessage.text(OrganizedPlayError.SignInRejected(""))
        assertTrue(text.contains("email address and password"))
        assertTrue(text.contains("may have changed"))
        assertFalse(FailureMessage.isSiteChange(OrganizedPlayError.SignInRejected("")))
    }

    @Test
    fun aRefusalWithPaizosWordsShowsThem() {
        val text = FailureMessage.text(OrganizedPlayError.SignInRejected("Incorrect password."))
        assertEquals("paizo.com didn't accept the sign-in: \u201CIncorrect password.\u201D", text)
    }

    /** The Swift's words for a status, which the kit's error doesn't know the site for. */
    @Test
    fun aStatusNamesPaizo() {
        val text = FailureMessage.text(HttpStatusError("Reading the Summary tab", 403))
        assertEquals("Reading the Summary tab failed: paizo.com answered with HTTP 403.", text)
        val gone = FailureMessage.text(HttpStatusError("Reading the Summary tab", 404))
        assertTrue("(Reading the Summary tab failed: paizo.com answered with HTTP 404)" in gone, gone)
    }

    /** What to do is said with it: this app has no way to change the kept password but signing in anew. */
    @Test
    fun aRefusalOfTheKeptPasswordSaysWhatToDo() {
        val advice = "Sign out, then sign in again with the right password."
        assertEquals(
            "paizo.com didn't accept the sign-in: \u201CIncorrect password.\u201D $advice",
            FailureMessage.text(KeptPasswordError.Refused("Incorrect password."))
        )
        assertEquals("paizo.com didn't accept your password. $advice", FailureMessage.text(KeptPasswordError.Refused()))
        assertTrue(FailureMessage.text(KeptPasswordError.Unanswered()).startsWith("paizo.com didn't answer."))
    }

    @Test
    fun connectionProblemsAreNotSiteChanges() {
        val offline = ConnectionError(ConnectionError.Code.NotConnectedToInternet)
        val timedOut = ConnectionError(ConnectionError.Code.TimedOut)
        val badUrl = ConnectionError(ConnectionError.Code.BadUrl)
        assertTrue(FailureMessage.text(offline).contains("not connected"))
        assertTrue(FailureMessage.text(timedOut).contains("didn't answer"))
        assertFalse(FailureMessage.isSiteChange(timedOut))
        assertEquals(badUrl.message, FailureMessage.text(badUrl))
    }

    /** An outage's error page, sent with an OK status, isn't announced as a changed site (#128). */
    @Test
    fun aPageWithoutTheSignInFormSaysTheSiteMayBeDown() {
        val text = FailureMessage.text(OrganizedPlayError.SignInPageMissing())
        assertTrue(text.contains("may be down. Try again later"))
        assertTrue(text.endsWith(FailureMessage.remedy))
        assertFalse(FailureMessage.isSiteChange(OrganizedPlayError.SignInPageMissing()))
    }

    @Test
    fun serverErrorsSayToTryLater() {
        val text = FailureMessage.text(HttpStatusError("Reading the Summary tab", 503))
        assertTrue(text.contains("Try again later"))
        assertEquals("Sign in to paizo.com first.", FailureMessage.text(OrganizedPlayError.NoCredentials()))
    }

    @Test
    fun everyConnectionCodeHasItsMessage() {
        val offline = "You are not connected to the internet. Connect and try again."
        val noAnswer = "paizo.com didn't answer. Check your connection, or try again later."
        val expected = mapOf(
            ConnectionError.Code.NotConnectedToInternet to offline,
            ConnectionError.Code.NetworkConnectionLost to noAnswer,
            ConnectionError.Code.DataNotAllowed to offline,
            ConnectionError.Code.InternationalRoamingOff to offline,
            ConnectionError.Code.TimedOut to noAnswer,
            ConnectionError.Code.CannotFindHost to noAnswer,
            ConnectionError.Code.CannotConnectToHost to noAnswer,
            ConnectionError.Code.DnsLookupFailed to noAnswer
        )
        for (code in ConnectionError.Code.entries) {
            assertEquals(expected[code] ?: code.description, FailureMessage.text(ConnectionError(code)), "$code")
        }
    }

    @Test
    fun aLibrarysOwnTextIsNeverShown() {
        val address = "https://paizo.com/cgi-bin/WebObjects/Store.woa/1/ajax/SESSIONID/0.1?_u=x"
        val failures = listOf(
            UnknownHostException(address),
            SocketTimeoutException("timeout reading $address"),
            IOException("unexpected end of stream on $address")
        )
        for (failure in failures) {
            assertFalse("SESSIONID" in FailureMessage.text(failure), "$failure")
        }
        assertEquals(
            "paizo.com didn't answer. Check your connection, or try again later.",
            FailureMessage.text(UnknownHostException(address))
        )
        assertEquals("The request failed.", FailureMessage.text(IOException(address)))
    }

    @Test
    fun anErrorWithoutAMessageIsNamedByItsType() {
        assertEquals("IllegalStateException", FailureMessage.text(IllegalStateException()))
        assertEquals("Something odd.", FailureMessage.text(IllegalStateException("Something odd.")))
    }
}
