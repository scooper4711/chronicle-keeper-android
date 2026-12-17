package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.networking.RequestCount
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * The sign-in screen (`SignInView`): the paizo.com email address and password, and signing in with them.
 *
 * The fields are typed on the main thread, and a text field can't wait for another thread, so `typeEmail` and
 * `typePassword` set their flows at once, from any thread. `state` follows them and the session in the lane.
 *
 * **The password** is held in the `password` flow while the user types, and nowhere else here: not in `state` or any
 * other data class, not in a message, a log or an exception. `submit` hands it to the session's `signIn` (inside
 * `Credentials`, whose `toString` hides it), and nowhere else. It is cleared when the sign-in succeeds and when the
 * account leaves the sign-in screen, for the demo or by signing in; while no sign-in screen is shown, typing is
 * dropped, so a key still in flight from its last frame can't put the password back. Nothing here offers it for
 * saving across the
 * end of the process: the app module must not put it in a `SavedStateHandle` or `rememberSaveable` either.
 */
class SignInScreen internal constructor(private val session: SessionLane) {
    private val mutableEmail = MutableStateFlow("")
    val email: StateFlow<String> = mutableEmail.asStateFlow()

    private val mutablePassword = MutableStateFlow("")
    val password: StateFlow<String> = mutablePassword.asStateFlow()

    /** Guards `isShown` and the two fields, so a field's change and the screen going away can't cross. */
    private val fields = Any()

    /** The sign-in screen is shown, or the session isn't made yet; the fields take typing only then. */
    private var isShown = true

    /** A sign-in that `submit` started hasn't ended: a second Return or tap does nothing until it has. */
    private val isSubmitting = AtomicBoolean(false)

    private val mutableState = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = mutableState.asStateFlow()

    init {
        session.show(mutableState) { made ->
            combine(email, password, made.isSigningIn, made.signInError, noteOf(made), ::stateOf)
        }
        session.act(::followTheScreen)
    }

    fun typeEmail(text: String) = synchronized(fields) {
        if (isShown) mutableEmail.value = text
    }

    fun typePassword(text: String) = synchronized(fields) {
        if (isShown) mutablePassword.value = text
    }

    /** Signs in with the fields as typed, the email trimmed of spaces; nothing unless both are filled in. */
    fun submit() {
        val account = credentials(email.value, password.value)
        if (!account.isComplete || !isSubmitting.compareAndSet(false, true)) return
        session.act { made -> signIn(made, account) }
    }

    private suspend fun signIn(made: AccountSession, account: Credentials) {
        try {
            made.signIn(account)
            if (made.signInError.value == null) clearFields()
        } finally {
            isSubmitting.set(false)
        }
    }

    /**
     * The Apple app's fields live as long as its sign-in screen, which goes away with any account but none. They are
     * cleared when it goes away and again when it comes back, so nothing typed in between is ever shown.
     */
    private suspend fun followTheScreen(made: AccountSession) {
        made.mode.collect { mode -> showScreen(mode == AccountSession.Mode.SignedOut) }
    }

    private fun showScreen(shown: Boolean) = synchronized(fields) {
        if (shown != isShown) clearFields()
        isShown = shown
    }

    private fun clearFields() = synchronized(fields) {
        mutableEmail.value = ""
        mutablePassword.value = ""
    }

    /** What the live account's calls wait on, as its refresh progress tells the status bar. */
    private fun noteOf(made: AccountSession): Flow<String?> =
        made.liveStore.refreshProgress.followLatest(::countsOf).map(::noteIn).distinctUntilChanged()

    private fun countsOf(progress: RefreshProgress?): Flow<RequestCount?> = progress?.state ?: flowOf(null)

    private fun noteIn(count: RequestCount?): String? = count?.note

    // Five arguments: the five flows `state` follows.
    private fun stateOf(email: String, password: String, isSigningIn: Boolean, error: String?, note: String?) =
        SignInState(
            isSigningIn, error, credentials(email, password).isComplete && !isSigningIn, note.takeIf { isSigningIn }
        )

    private fun credentials(email: String, password: String) =
        Credentials(email = PageText.trimmedOfSpaces(email), password = password)
}
