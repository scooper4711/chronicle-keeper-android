package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.parsing.SignInFormParser
import io.github.scooper4711.tabletopkit.http.html
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SignInReplyTest {
    private val signedIn = "<html><body><table class=\"characters\"></table></body></html>"
    private val form = "<form><input type=\"password\" name=\"zzz\"></form>"

    @Test
    fun anAccountPageMeansSignedIn() {
        SignInReply.check(reply = "<html></html>", accountPage = signedIn)
    }

    @Test
    fun theFormAgainIsARefusal() {
        val error = assertFailsWith<OrganizedPlayError.SignInRejected> {
            SignInReply.check(reply = form, accountPage = form)
        }
        assertEquals(OrganizedPlayError.SignInRejected(""), error)
    }

    @Test
    fun findsPaizosErrorText() {
        val markups = listOf(
            "<span class=\"error\">Wrong password</span>", "<font color=red>Wrong password</font>",
            "<div id=\"loginError\"> Wrong password </div>", "<p style=\"color: red\">Wrong password</p>"
        )
        for (markup in markups) {
            assertEquals("Wrong password", SignInReply.errorText(form + markup), markup)
        }
    }

    @Test
    fun noFormAndNoAccountIsAChange() {
        assertFailsWith<OrganizedPlayError> {
            SignInReply.check(reply = "<script>window.location='/mfa'</script>", accountPage = form)
        }
    }

    @Test
    fun captchasAreNotSupported() {
        for (marker in listOf("g-recaptcha", "h-captcha", "cf-turnstile")) {
            assertFailsWith<OrganizedPlayError>(marker) {
                SignInReply.checkSupported("<div class=\"$marker\"></div>")
            }
        }
    }

    @Test
    fun recognizesThePasswordFieldHoweverItIsWritten() {
        for (attribute in listOf("type=\"password\"", "type='password'", "TYPE=password ", "type = \"password\"")) {
            assertTrue(SignInFormParser.isSignInPage("<input $attribute name=\"zzz\">"), attribute)
            assertFalse(SignInFormParser.isSignInPage("<input type=\"passwordless\">"), attribute)
        }
    }

    @Test
    fun theInnermostMessageIsPaizos() {
        val nested = "<div class=\"error\"><b>Important</b><div class=\"error\">Not valid.</div></div>"
        assertEquals("Not valid.", SignInReply.errorText(form + nested))
    }

    @Test
    fun aReplyWithoutAMessageHasNone() {
        assertEquals("", SignInReply.errorText(form))
        assertEquals("", SignInReply.errorText(form + "<span class=\"error\">\u00A0</span>"))
    }

    @Test
    fun aLongMessageKeepsItsFirstTwoHundredLetters() {
        val accented = "e\u0301".repeat(250)
        val text = SignInReply.errorText("<p class=\"error\">$accented</p>")
        assertEquals("e\u0301".repeat(200), text)
    }

    @Test
    fun aPageWithoutACaptchaIsSupported() {
        SignInReply.checkSupported("<form><input type=\"password\"></form>")
    }
}
