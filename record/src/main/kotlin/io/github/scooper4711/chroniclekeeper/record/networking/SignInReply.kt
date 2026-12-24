package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.parsing.SignInFormParser
import io.github.scooper4711.tabletopkit.accounts.SignInAnswer
import java.text.BreakIterator
import java.util.Locale
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Tells a refused sign-in from a sign-in that paizo.com no longer handles the way the app expects, so that a change
 * on the site never looks like a wrong password.
 */
object SignInReply {
    private const val MOST_LETTERS = 200

    private val errorSelector = listOf(
        "[class*=error]", "[class*=Error]", "[class*=alert]", "[class*=warning]", "[id*=error]", "[id*=Error]",
        "font[color=red]", "font[color=#ff0000]", "[style*=color: red]", "[style*=color:red]"
    ).joinToString(", ")

    private val captchaMarkers = listOf("g-recaptcha", "h-captcha", "cf-turnstile", "recaptcha/api", "hcaptcha.com")

    /**
     * Throws unless the account page shows the user signed in.
     * @param reply what paizo.com answered to the submitted form.
     * @param accountPage the account page read after submitting.
     */
    fun check(reply: String, accountPage: String) {
        if (!SignInFormParser.isSignInPage(accountPage)) return
        if (!SignInFormParser.isSignInPage(reply)) {
            throw OrganizedPlayError.SignInChanged(
                "paizo.com took the sign-in but still asks for a password, so its sign-in has changed"
            )
        }
        throw OrganizedPlayError.SignInRejected(errorText(reply))
    }

    /** Whether paizo.com took the kept password. Throws when its answer can't be told, which isn't a refusal. */
    internal fun answer(reply: String, accountPage: String): SignInAnswer = try {
        check(reply, accountPage)
        SignInAnswer.Accepted
    } catch (error: OrganizedPlayError.SignInRejected) {
        SignInAnswer.Refused(error.paizoSays)
    }

    /** Throws when the sign-in page asks for something the app can't give, such as a captcha. */
    fun checkSupported(signInPage: String) {
        val lowered = signInPage.lowercase(Locale.ROOT)
        if (captchaMarkers.any { it in lowered }) {
            throw OrganizedPlayError.SignInChanged("paizo.com now asks for a captcha, which the app can't answer")
        }
    }

    /** The first error message the reply shows, or empty when it shows none the app can find. */
    internal fun errorText(html: String): String {
        val elements = try {
            Jsoup.parse(html).select(errorSelector)
        } catch (_: RuntimeException) {
            return ""
        }
        // The innermost match: Paizo nests its message inside a box of the same class with an "Important" title.
        val innermost = elements.filter { it.select(errorSelector).size == 1 }
        val text = innermost.map(::trimmedText).firstOrNull { it.isNotEmpty() } ?: return ""
        return firstLetters(text, MOST_LETTERS)
    }

    /** The element's text without white space or line breaks at either end, as Foundation's set has them. */
    private fun trimmedText(element: Element): String = element.text().trim { character ->
        Character.isWhitespace(character) || Character.isSpaceChar(character) || character == '\u0085'
    }

    /** The first `count` letters as a reader sees them, as Swift's `prefix` counts: an accent stays with its letter. */
    private fun firstLetters(text: String, count: Int): String {
        val letters = BreakIterator.getCharacterInstance(Locale.ROOT)
        letters.setText(text)
        var end = 0
        repeat(count) {
            val next = letters.next()
            if (next == BreakIterator.DONE) return text
            end = next
        }
        return text.substring(0, end)
    }
}
