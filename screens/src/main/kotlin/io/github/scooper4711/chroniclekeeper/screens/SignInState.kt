package io.github.scooper4711.chroniclekeeper.screens

/**
 * What the sign-in screen shows besides the two fields (`SignInView`). It never holds the password, so its
 * `toString` can't show it.
 */
data class SignInState(
    /** A sign-in is under way: the Sign In button shows a spinner. */
    val isSigningIn: Boolean = false,
    /** Why the last sign-in failed, shown under the fields; null when it didn't. */
    val error: String? = null,
    /** Both fields are filled in (the email trimmed of spaces) and no sign-in is under way. */
    val canSignIn: Boolean = false,
    /**
     * What the sign-in waits on, when paizo.com is slow or a call is retried (#158), shown under the button; null
     * when nothing is, and always when no sign-in is under way.
     */
    val note: String? = null
) {
    /** The fields take no typing while a sign-in is under way. */
    val areFieldsEnabled: Boolean
        get() = !isSigningIn

    /**
     * "Try the Demo Account" waits for a sign-in under way, which would otherwise keep the password and leave the demo
     * when paizo.com answers. The Apple app's sign-in form is a sheet over the screen, so its demo can't be reached.
     */
    val canTryTheDemo: Boolean
        get() = !isSigningIn
}
