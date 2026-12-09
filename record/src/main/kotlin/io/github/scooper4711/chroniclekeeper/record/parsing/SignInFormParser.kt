package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import io.github.scooper4711.chroniclekeeper.record.networking.FormField
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText.SPACE

/**
 * The sign-in form: where it posts, its hidden fields, and the Ajax button that submits it. `toString` names the
 * fields but none of their values and not the action, which is bound to the sign-in session.
 */
data class SignInForm(
    val action: String,
    val hiddenFields: Map<String, String>,
    val emailField: String,
    val passwordField: String,
    val buttonName: String,
    val containerID: String
) {
    /**
     * The fields to post: the hidden ones in the order of their names, then the email address, the password and the
     * button. Names compare by UTF-16 units here and by Unicode scalars in Swift, which is the same order for the
     * ASCII names paizo.com uses.
     */
    fun fields(credentials: Credentials): List<FormField> =
        hiddenFields.entries.sortedBy { it.key }.map { FormField(it.key, it.value) } + listOf(
            FormField(emailField, credentials.email),
            FormField(passwordField, credentials.password),
            FormField("AJAX_SUBMIT_BUTTON_NAME", buttonName)
        )

    override fun toString(): String =
        "SignInForm(hidden fields ${hiddenFields.keys.sorted()}, email field $emailField, password field " +
            "$passwordField, container $containerID)"

    /** The Ajax form of the action: `/wo/` becomes `/ajax/`. */
    val ajaxActionPath: String
        get() = action.replace("/wo/", "/ajax/")
}

object SignInFormParser {
    private const val OPERATION = "Reading the sign-in page"

    /** Any quoting and spacing, so a small markup change still counts as the sign-in page. */
    private val passwordInputPattern =
        Regex("type$SPACE*=$SPACE*[\"']?password\\b", RegexOption.IGNORE_CASE)
    private val buttonTargetPattern = Regex("ASB\\.update\\('([^']+)'")

    /** True when the page asks for a password, which means the app isn't signed in. */
    fun isSignInPage(html: String): Boolean = passwordInputPattern.containsMatchIn(html)

    fun form(html: String): SignInForm {
        val document = parseDocument(html, OPERATION)
        val form = document.select("form").firstOrNull { it.select("input[type=password]").isNotEmpty() }
            ?: throw noForm()
        val password = form.select("input[type=password]").firstOrNull() ?: throw noForm()
        val email = form.select("input[type=text], input[type=email]").firstOrNull() ?: throw noForm()
        val button = form.select("button").firstOrNull { it.text() == "Sign In" } ?: throw noForm()
        val container = buttonTargetPattern.find(button.attr("onclick"))
            ?: throw ParsingError(OPERATION, "the Sign In button has no Ajax target")
        // A later field of the same name wins, as it does in the Swift dictionary that is filled in order.
        val hidden = form.select("input[type=hidden]").associate { it.attr("name") to it.attr("value") }
        return SignInForm(
            action = form.attr("action"),
            hiddenFields = hidden,
            emailField = email.attr("name"),
            passwordField = password.attr("name"),
            buttonName = button.attr("name"),
            containerID = container.groupValues[1]
        )
    }

    private fun noForm(): ParsingError = ParsingError(OPERATION, "there is no sign-in form")
}
