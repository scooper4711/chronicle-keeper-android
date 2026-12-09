package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.Fixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Swift's own tests of the sign-in form live in `AccountSessionTests`, a later package's: these are the port's. */
class SignInFormParserTest {
    @Test
    fun readsTheSignInFormOfThePage() {
        val form = SignInFormParser.form(Fixture.text("sign-in"))
        assertEquals("e", form.emailField)
        assertEquals("zzz", form.passwordField)
        assertEquals("0.1.15.11.3.1.3.2.3.3.7.3.2.1.3.1.1.5", form.buttonName)
        assertEquals("SignInPageAjaxSignIn", form.containerID)
        assertEquals("organizedplay/myAccount", form.hiddenFields["path"])
        assertEquals("v5748dmtz07mo", form.hiddenFields["o"])
        assertEquals("", form.hiddenFields["p"])
        assertTrue(form.ajaxActionPath.contains("/ajax/SESSIONID"))
    }

    @Test
    fun readsTheFormOfARejectedSignInToo() {
        val form = SignInFormParser.form(Fixture.text("sign-in-rejected-ajax"))
        assertEquals("zzz", form.passwordField)
    }

    @Test
    fun recognizesAPageThatAsksForAPassword() {
        assertTrue(SignInFormParser.isSignInPage(Fixture.text("sign-in")))
        assertTrue(SignInFormParser.isSignInPage("<input TYPE = 'password'>"))
        assertTrue(SignInFormParser.isSignInPage("<input type=password>"))
        assertFalse(SignInFormParser.isSignInPage(Fixture.text("summary")))
    }

    @Test
    fun aPageWithoutAFormIsAParsingError() {
        val error = assertFailsWith<ParsingError> { SignInFormParser.form("<p>Hello</p>") }
        assertEquals("Reading the sign-in page failed: there is no sign-in form", error.message)
    }

    @Test
    fun aSignInButtonWithoutATargetIsAParsingError() {
        val html = Fixture.text("sign-in").replace("ASB.update", "elsewhere")
        val error = assertFailsWith<ParsingError> { SignInFormParser.form(html) }
        assertEquals("the Sign In button has no Ajax target", error.reason)
    }

    @Test
    fun theSummaryPageCardLinkResolvesAgainstTheBase() {
        val html = """<a href="/cgi-bin/downloadOrgPlayCard?x=1">Download Your Venture-Captain Card</a>"""
        val link = SummaryPageParser.cardLink(html, "https://paizo.com/organizedplay/myAccount")
        assertEquals("Venture-Captain", link?.title)
        assertEquals("https://paizo.com/cgi-bin/downloadOrgPlayCard?x=1", link?.downloadURL)
        assertEquals("Organized Play", SummaryPageParser.cardLink(
            """<a href="/downloadOrgPlayCard">Card</a>""", "https://paizo.com"
        )?.title)
        assertEquals(null, SummaryPageParser.cardLink("<p>No card</p>", "https://paizo.com"))
    }
}
