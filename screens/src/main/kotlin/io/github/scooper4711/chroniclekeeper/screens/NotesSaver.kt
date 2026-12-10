package io.github.scooper4711.chroniclekeeper.screens

import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** What the user typed in a character's notes. */
internal data class NotesEdit(val characterId: String, val text: String)

/** What reaches the saver: an edit, or the order to save what waits now. */
internal sealed interface NotesInput {
    data class Edited(val edit: NotesEdit) : NotesInput

    data object Flush : NotesInput
}

/**
 * Saves notes once the user pauses. The Swift saves with every keystroke; here each save writes the settings file
 * (two files written and synced), so a save waits until `quietMillis` pass without a new edit. An edit to another
 * character's notes, and `Flush` (the page leaving the screen), save what waits at once, so nothing is lost to a
 * change of page. Runs in the store's lane, one thing at a time.
 */
internal class NotesSaver(private val quietMillis: Long, private val save: (NotesEdit) -> Unit) {
    /** Takes inputs until the flow ends; the caller launches it in the lane. */
    suspend fun run(inputs: Flow<NotesInput>) = coroutineScope {
        var waiting: NotesEdit? = null
        var timer: Job? = null
        inputs.collect { input ->
            timer?.cancel()
            val earlier = waiting
            val edit = (input as? NotesInput.Edited)?.edit
            // What waits goes at once when this is a flush (no edit) or another character's notes.
            if (earlier != null && earlier.characterId != edit?.characterId) {
                save(earlier)
                waiting = null
            }
            if (edit == null) return@collect
            waiting = edit
            timer = launch {
                delay(quietMillis)
                save(edit)
                waiting = null
            }
        }
    }

    companion object {
        /** How long the notes stay still before they are saved. */
        const val QUIET_MILLIS = 500L
    }
}
