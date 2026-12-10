package io.github.scooper4711.chroniclekeeper.ui

import android.content.ClipboardManager
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real clipboard (the Swift's `SystemTextPasteboardTests.copyReplacesWhatAPasteboardHeld`). */
@RunWith(AndroidJUnit4::class)
class SystemClipboardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun copyReplacesWhatAClipboardHeld() {
        // From Android 10 only the app in the foreground reads the clipboard: the rule's activity is it.
        compose.setContent { Text("Clipboard test") }
        compose.waitForIdle()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnUiThread {
            val clipboard = SystemClipboard(context)
            clipboard.copy("old")
            clipboard.copy("123456")
            val clip = requireNotNull(context.getSystemService(ClipboardManager::class.java).primaryClip)
            assertEquals(1, clip.itemCount)
            assertEquals("123456", clip.getItemAt(0).text.toString())
        }
    }
}
