package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/**
 * The sign-in screen (`SignInView`): the paizo.com email address and password, and signing in with them.
 *
 * The fields are typed on the main thread, and a text field can't wait for another thread, so `typeEmail` and
 * `typePassword` set their flows at once, from any thread. `state` follows them and the session in the lane.
 *
 * **The password** is held in the `password` flow while the user types, and nowhere else here: not in `state` or any
 * other data class, not in a message, a log or an exception. `submit` hands it to the session's `signIn` (inside
 * `Credentials`, whose `toString` hides it), and nowhere else. It is cleared when the sign-in succeeds and when the
 * account leaves the sign-in screen, for the demo or by signing in. Nothing here offers it for saving across the
 * end of the process: the app module must not put it in a `SavedStateHandle` or `rememberSaveable` either.
 */
class SignInScreen internal constructor(private val session: SessionLane) {
    private val mutableEmail = MutableStateFlow("")
    val email: StateFlow<String> = mutableEmail.asStateFlow()

    private val mutablePassword = MutableStateFlow("")
    val password: StateFlow<String> = mutablePassword.asStateFlow()

    private val mutableState = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = mutableState.asStateFlow()

    init {
        session.show(mutableState) { made ->
            combine(email, password, made.isSigningIn, made.signInError, ::stateOf)
        }
        session.act(::clearFieldsOnLeaving)
    }

    fun typeEmail(text: String) {
        mutableEmail.value = text
    }

    fun typePassword(text: String) {
        mutablePassword.value = text
    }

    /** Signs in with the fields as typed, the email trimmed of spaces; nothing unless both are filled in. */
    fun submit() {
        val account = credentials(email.value, password.value)
        if (!account.isComplete) return
        session.act { made ->
            made.signIn(account)
            if (made.signInError.value == null) mutablePassword.value = ""
        }
    }

    /** The Apple app's fields live as long as its sign-in screen, which goes away with any account but none. */
    private suspend fun clearFieldsOnLeaving(made: AccountSession) {
        made.mode.collect { mode ->
            if (mode != AccountSession.Mode.SignedOut) {
                mutableEmail.value = ""
                mutablePassword.value = ""
            }
        }
    }

    // Four arguments: the four flows `state` follows.
    private fun stateOf(email: String, password: String, isSigningIn: Boolean, error: String?) =
        SignInState(isSigningIn, error, credentials(email, password).isComplete && !isSigningIn)

    private fun credentials(email: String, password: String) =
        Credentials(email = PageText.trimmedOfSpaces(email), password = password)
}
