package io.github.scooper4711.chroniclekeeper.screens

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The note on the ID card that says what was copied (`OrganizedPlayCardView`'s `copiedID`): it shows the number after
 * a tap and goes `HIDE_AFTER_MILLIS` later; a new tap in between shows the new number and starts the wait afresh.
 * Used from the main thread.
 */
class CopyNote(private val scope: CoroutineScope, private val hideAfterMillis: Long = HIDE_AFTER_MILLIS) {
    private val mutableCopied = MutableStateFlow<String?>(null)

    /** The number the note says was copied; null while it is hidden. */
    val copied: StateFlow<String?> = mutableCopied.asStateFlow()

    private var hiding: Job? = null

    /** Shows `number` as copied, for two seconds from now. */
    fun show(number: String) {
        hiding?.cancel()
        mutableCopied.value = number
        hiding = scope.launch {
            delay(hideAfterMillis)
            mutableCopied.value = null
        }
    }

    companion object {
        /** The Swift's two seconds. */
        const val HIDE_AFTER_MILLIS = 2_000L
    }
}
