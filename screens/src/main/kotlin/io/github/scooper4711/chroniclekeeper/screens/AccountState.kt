package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.AccountSession

/**
 * Which account the app shows, and so which screen: the sign-in screen while `SignedOut`, the browser for an
 * account (`MainWindow`). `Loading` and `Unavailable` come before the session exists, which the Apple app makes
 * before its first window.
 */
sealed interface AccountState {
    /** The session is being made: it reads the app's files and the credential store first. */
    data object Loading : AccountState

    /** The session couldn't be made; `message` says why, as the status bar would say it. */
    data class Unavailable(val message: String) : AccountState

    data object SignedOut : AccountState

    data class SignedIn(val email: String) : AccountState

    data object Demo : AccountState

    companion object {
        /** The state of a session in `mode`. */
        fun of(mode: AccountSession.Mode): AccountState = when (mode) {
            AccountSession.Mode.SignedOut -> SignedOut
            is AccountSession.Mode.SignedIn -> SignedIn(mode.email)
            AccountSession.Mode.Demo -> Demo
        }
    }
}
