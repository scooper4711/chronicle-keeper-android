package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Update Password: a new password for the account that is signed in, after paizo.com refused the kept one (#142).
 *
 * It asks for the password alone, and the session takes the email from the kept account, so the record on the device
 * can't come under another account. The Apple app's form lets another account sign in here; in this app that is
 * signing out first.
 *
 * **The password** is held as in `SignInScreen`: in the `password` flow while it is typed and nowhere else, never in
 * a saved state. It is cleared when the dialog is closed, and after an accepted one once the read that follows ends.
 */
class PasswordScreen internal constructor(private val session: SessionLane) {
    private val mutableEmail = MutableStateFlow("")

    /** Whose password it is; empty unless an account is signed in. */
    val email: StateFlow<String> = mutableEmail.asStateFlow()

    private val mutablePassword = MutableStateFlow("")
    val password: StateFlow<String> = mutablePassword.asStateFlow()

    /** The check under way: a second press does nothing until it has ended. */
    private val check = AtomicReference<Job?>(null)

    private val mutableState = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = mutableState.asStateFlow()

    init {
        session.show(mutableEmail) { made ->
            made.mode.map { (it as? AccountSession.Mode.SignedIn)?.email.orEmpty() }
        }
        session.show(mutableState) { made ->
            combine(password, made.isSigningIn, made.signInError, noteOf(made)) { typed, isSigningIn, error, note ->
                SignInState(isSigningIn, error, typed.isNotEmpty() && !isSigningIn, note.takeIf { isSigningIn })
            }
        }
    }

    fun typePassword(text: String) {
        mutablePassword.value = text
    }

    /** Sends the password as typed, once; nothing while it is empty or a check is under way. */
    fun submit() {
        val typed = password.value
        if (typed.isEmpty() || check.get()?.isActive == true) return
        check.set(session.start { made -> update(made, typed) })
    }

    /**
     * The dialog was closed. A check under way is canceled and keeps nothing, and its failure isn't left for the
     * sign-in screen to show later.
     */
    fun close() {
        check.getAndSet(null)?.cancel()
        mutablePassword.value = ""
        session.act(AccountSession::forgetSignInError)
    }

    private suspend fun update(made: AccountSession, typed: String) {
        made.updatePassword(typed)
        if (made.signInError.value == null) mutablePassword.value = ""
    }
}
