package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import io.github.scooper4711.tabletopkit.accounts.KeptPasswordError
import io.github.scooper4711.tabletopkit.files.StorageError
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * What to tell the user when talking to paizo.com fails: one message for each kind of failure, so a change on Paizo's
 * website is never shown as a wrong password, an empty list or a spinner that never stops.
 *
 * The texts are the Swift's, word for word, but for `remedy`; they move to string resources with the screens.
 */
object FailureMessage {
    /**
     * Where to find a version that follows a change. The Swift has one text for the App Store and one for its own
     * GitHub releases; this app is released on GitHub too, so it is the second with this app's repository.
     */
    val remedy: String = "Look for a newer version at github.com/scooper4711/chronicle-keeper-android/releases."

    private const val NO_ANSWER = "paizo.com didn't answer. Check your connection, or try again later."

    /** The message for `error`, as the sign-in screen and the status bar show it. */
    fun text(error: Throwable): String {
        if (isSiteChange(error)) return siteChanged(detail(error))
        // A failed save or load of the app's own files is not a lost connection, whatever it was caused by.
        if (error is StorageError) return descriptionOf(error)
        if (error is IOException) return text(ConnectionError.from(error))
        // A cancellation that reaches a message isn't the asker's own (that one shows nothing): somebody gave up
        // waiting for an answer.
        if (error is CancellationException) return text(ConnectionError(ConnectionError.Code.TimedOut))
        return when {
            error is HttpStatusError -> text(error)
            error is OrganizedPlayError.SignInPageMissing ->
                "paizo.com sent a page without its sign-in form, so it may be down. Try again later. If this " +
                    "keeps happening, Paizo's website may have changed. " + remedy
            error is OrganizedPlayError.SignInRejected && error.paizoSays.isEmpty() ->
                "paizo.com didn't accept the email address and password. If they are right, Paizo's sign-in may " +
                    "have changed. " + remedy
            error is KeptPasswordError -> text(error)
            else -> descriptionOf(error)
        }
    }

    private fun text(error: HttpStatusError): String =
        if (error.status < 500) {
            descriptionOf(error)
        } else {
            "${error.operation} failed: paizo.com isn't working right now (HTTP ${error.status}). Try again later."
        }

    /** Why the kept password didn't help, and what does: this app has no way to change it but signing in anew. */
    private fun text(error: KeptPasswordError): String {
        if (error is KeptPasswordError.Unanswered) return NO_ANSWER
        val refused = error as? KeptPasswordError.Refused ?: return descriptionOf(error)
        val why = if (refused.words.isEmpty()) "your password." else "the sign-in: \u201C${refused.words}\u201D"
        return "paizo.com didn't accept $why Sign out, then sign in again with the right password."
    }

    /**
     * True when Paizo's pages or answers don't look the way the app reads them: a passing hiccup, nearly always, or
     * else a change on the site.
     */
    fun isSiteChange(error: Throwable): Boolean = when (error) {
        is ParsingError, is OrganizedPlayError.SignInChanged, is OrganizedPlayError.UnexpectedPage,
        is OrganizedPlayError.IncompletePaging -> true
        is HttpStatusError -> error.status == 404 || error.status == 410
        else -> false
    }

    /**
     * Says what happened, to try again first, since paizo.com often fails for a moment and a second try nearly always
     * works (#154), and where to find a version that follows a change that lasts.
     */
    fun siteChanged(detail: String): String =
        "Chronicle Keeper couldn't read paizo.com ($detail). paizo.com often stumbles for a moment, so try again in " +
            "a few minutes. If it keeps happening, Paizo's website may have changed. " + remedy

    /** A `ParsingError`'s message is the Swift's `description`: "operation failed: reason". */
    private fun detail(error: Throwable): String = descriptionOf(error).trim('.', ' ')

    /**
     * A connection that failed. Any other `IOException` is first turned into a `ConnectionError`, so the library's
     * own text, which can hold the address, is never shown.
     */
    private fun text(error: ConnectionError): String = when (error.code) {
        ConnectionError.Code.NotConnectedToInternet, ConnectionError.Code.DataNotAllowed,
        ConnectionError.Code.InternationalRoamingOff ->
            "You are not connected to the internet. Connect and try again."
        // A lost connection too: the site can close one while the device is online.
        ConnectionError.Code.TimedOut, ConnectionError.Code.CannotFindHost, ConnectionError.Code.CannotConnectToHost,
        ConnectionError.Code.DnsLookupFailed, ConnectionError.Code.NetworkConnectionLost -> NO_ANSWER
        else -> error.code.description
    }

    /** Swift's `localizedDescription`: the error's own message, or its type's name when it has none. */
    private fun descriptionOf(error: Throwable): String =
        if (error is HttpStatusError) {
            "${error.operation} failed: paizo.com answered with HTTP ${error.status}."
        } else {
            error.message ?: error.javaClass.simpleName
        }
}
