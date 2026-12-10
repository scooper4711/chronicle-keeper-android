package io.github.scooper4711.chroniclekeeper.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Where a text is copied to: the system clipboard, or a stand-in in a test (the Swift's `TextPasteboard`). */
interface Clipboard {
    /** Makes `text` the clipboard's one item, replacing what it held. */
    fun copy(text: String)
}

/** The system clipboard. The text is no secret, so it is not marked sensitive. */
class SystemClipboard(context: Context) : Clipboard {
    private val manager = context.getSystemService(ClipboardManager::class.java)

    override fun copy(text: String) {
        manager.setPrimaryClip(ClipData.newPlainText(LABEL, text))
    }

    private companion object {
        const val LABEL = "Organized Play ID"
    }
}

/** The clipboard the screen copies to; null (the default) is the system's. A test provides its own. */
val LocalTextClipboard = compositionLocalOf<Clipboard?> { null }

/** The clipboard to copy to here: the one provided, or the system's. */
@Composable
fun currentClipboard(): Clipboard {
    val provided = LocalTextClipboard.current
    val context = LocalContext.current
    return provided ?: remember(context) { SystemClipboard(context) }
}
