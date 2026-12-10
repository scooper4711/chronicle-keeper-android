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
    val canSignIn: Boolean = false
) {
    /** The fields take no typing while a sign-in is under way. */
    val areFieldsEnabled: Boolean
        get() = !isSigningIn
}
