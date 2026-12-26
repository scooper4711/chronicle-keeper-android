package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * The account session, made in the store's lane, and the one way a screen reaches it.
 *
 * Making the session reads files and the credential store, so it happens in the lane too, once, when the app's
 * screen is made; `onFailure` is told why when it can't be made. Every screen's action goes through `act`, and every
 * flow a screen shows of the session through `show`: both run in the lane once the session exists, so an action
 * called before that happens afterward, and neither does anything when the session couldn't be made. Both may be
 * called from any thread, the main one included; what they run is the lane's.
 */
internal class SessionLane(
    private val lane: CoroutineScope,
    makeSession: () -> AccountSession,
    onFailure: (String) -> Unit
) {
    /** The session, or null when it couldn't be made. A failure is caught, so it doesn't end the lane's scope. */
    private val made: Deferred<AccountSession?> = lane.async { make(makeSession, onFailure) }

    /** Runs `work` in the lane on the session once it is made. */
    fun act(work: suspend (AccountSession) -> Unit) {
        start(work)
    }

    /** The same, for work that its screen may cancel. */
    fun start(work: suspend (AccountSession) -> Unit): Job = lane.launch { made.await()?.let { work(it) } }

    /** Keeps `into` at what `flow` makes of the session, from the moment the session is made. */
    fun <T> show(into: MutableStateFlow<T>, flow: (AccountSession) -> Flow<T>) = act { flow(it).collect(into) }

    private fun make(makeSession: () -> AccountSession, onFailure: (String) -> Unit): AccountSession? =
        try {
            makeSession()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onFailure(FailureMessage.text(error))
            null
        }
}
