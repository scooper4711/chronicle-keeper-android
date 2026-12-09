package io.github.scooper4711.chroniclekeeper.record.networking

/**
 * What went wrong talking to paizo.com, with the operation it happened in. The message is the Swift's
 * `errorDescription`, word for word. No message holds an address, a form field's value or a cookie.
 */
sealed class OrganizedPlayError(message: String) : Exception(message) {
    data class Http(val operation: String, val status: Int) :
        OrganizedPlayError("$operation failed: paizo.com answered with HTTP $status.")

    /** paizo.com showed the sign-in form again. `paizoSays` is its own error text, or empty when it gave none. */
    data class SignInRejected(val paizoSays: String) : OrganizedPlayError(
        if (paizoSays.isEmpty()) {
            "paizo.com didn't accept the email address and password."
        } else {
            "paizo.com didn't accept the sign-in: \u201C$paizoSays\u201D"
        }
    )

    /** Signing in no longer works the way the app does it, such as a new captcha or a different flow. */
    data class SignInChanged(val reason: String) : OrganizedPlayError("Signing in to paizo.com failed: $reason.")

    class NoCredentials : OrganizedPlayError("Sign in to paizo.com first.") {
        override fun equals(other: Any?): Boolean = other is NoCredentials

        override fun hashCode(): Int = javaClass.hashCode()
    }

    data class IncompletePaging(val read: Int, val total: Int) :
        OrganizedPlayError("Reading the Sessions tab stopped after $read of $total sessions.")

    data class UnexpectedPage(val operation: String) :
        OrganizedPlayError("$operation failed: paizo.com showed a page the app doesn't recognize.")

    /** paizo.com answered with a page that isn't its sign-in page at all, such as an error or maintenance page. */
    class SignInPageMissing :
        OrganizedPlayError("Opening the sign-in page failed: paizo.com sent a page without its sign-in form.") {
        override fun equals(other: Any?): Boolean = other is SignInPageMissing

        override fun hashCode(): Int = javaClass.hashCode()
    }
}
