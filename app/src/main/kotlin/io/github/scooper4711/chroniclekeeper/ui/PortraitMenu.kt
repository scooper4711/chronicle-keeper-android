package io.github.scooper4711.chroniclekeeper.ui

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.files.PickedBytes
import io.github.scooper4711.chroniclekeeper.files.PickedFile
import io.github.scooper4711.chroniclekeeper.files.PortraitImport
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.PortraitChoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whether the portrait's menu is `isOpen`, and whether the clipboard held a picture when it was opened. */
data class PortraitMenuOpening(val isOpen: Boolean, val hasClipboardImage: Boolean)

/**
 * The portrait's menu (`CharacterHeader.portraitMenu`): Paste Image when the clipboard holds a picture, Choose from
 * Photos and Choose from Files, and Remove Portrait when the character has one. `hasClipboardImage` is read when the
 * menu opens (see `ClipboardImage`). "Use Demiplane Portrait" shows for a character with a Demiplane sheet. Dropping a
 * picture is left out.
 *
 * The pickers need no permission: the photo picker and the document picker hand the app the one picture the user
 * chose. Every picked picture is read off the main thread (`PickedFile.read`) and scaled off it (`PortraitImport`).
 */
@Composable
fun PortraitMenu(
    opening: PortraitMenuOpening,
    page: CharacterPageState,
    onDismiss: () -> Unit,
    screen: CharacterPageScreen
) {
    val (isOpen, hasClipboardImage) = opening
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offer by screen.demiplane.offer.collectAsStateWithLifecycle()
    val demiplane = offer?.takeIf { it.characterId == page.id }
    val import = remember(screen) { PortraitImport(screen) }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { scope.importFrom(context, import, page.id, it) }
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { scope.importFrom(context, import, page.id, it) }
    }
    DropdownMenu(expanded = isOpen, onDismissRequest = onDismiss) {
        for (choice in PortraitChoice.menu(hasClipboardImage, demiplane != null, page.hasPortrait)) {
            val choose = {
                onDismiss()
                when (choice) {
                    PortraitChoice.PasteImage -> scope.paste(context, import, page.id)
                    PortraitChoice.UseDemiplane -> screen.demiplane.use(page.id)
                    PortraitChoice.ChoosePhoto ->
                        photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    PortraitChoice.ChooseFile -> files.launch(arrayOf(IMAGES))
                    PortraitChoice.Remove -> screen.removePortrait(page.id)
                }
            }
            // Off while the portrait is read, as the settings form's button is.
            val isOn = choice != PortraitChoice.UseDemiplane || demiplane?.isReading == false
            DropdownMenuItem(text = { ChoiceText(choice, isOn) }, onClick = choose, enabled = isOn)
        }
    }
}

@Composable
private fun ChoiceText(choice: PortraitChoice, isOn: Boolean) {
    val label = when (choice) {
        PortraitChoice.PasteImage -> R.string.paste_image
        PortraitChoice.UseDemiplane -> R.string.use_demiplane_portrait
        PortraitChoice.ChoosePhoto -> R.string.choose_from_photos
        PortraitChoice.ChooseFile -> R.string.choose_from_files
        PortraitChoice.Remove -> R.string.remove_portrait
    }
    // Remove is destructive, in the error color.
    val scheme = MaterialTheme.colorScheme
    // An item that is off keeps the menu's own faded color.
    val color = if (choice == PortraitChoice.Remove) scheme.error else if (isOn) scheme.onSurface else Color.Unspecified
    Text(stringResource(label), color = color)
}

private fun CoroutineScope.importFrom(context: Context, import: PortraitImport, number: String, uri: Uri) {
    launch { import.save(number, PickedFile.read(context.contentResolver, uri)) }
}

/** Pastes the clipboard's picture; the read, which Android announces to the user, happens only now. */
private fun CoroutineScope.paste(context: Context, import: PortraitImport, number: String) {
    launch {
        val uri = ClipboardImage.uri(context)
        val picked = if (uri == null) PickedBytes.Unreadable else PickedFile.read(context.contentResolver, uri)
        import.save(number, picked)
    }
}

/** What the picture pickers accept. */
private const val IMAGES = "image/*"

/**
 * The picture on the system clipboard. Whether there is one is read from the clip's description, which Android lets
 * an app read without a notice; the clip's content is read only when the user chooses Paste Image, as reading it
 * shows Android's "pasted" notice. The Swift watches the clipboard once a second (`watchClipboard`): Android has no
 * change count to make that cheap, so the menu asks when it opens instead.
 */
object ClipboardImage {
    fun isThere(context: Context): Boolean {
        val manager = context.getSystemService(ClipboardManager::class.java) ?: return false
        return manager.primaryClipDescription?.hasMimeType(IMAGES) == true
    }

    /** The first item's address when it is a picture; null for none. */
    suspend fun uri(context: Context): Uri? = withContext(Dispatchers.Default) {
        val manager = context.getSystemService(ClipboardManager::class.java) ?: return@withContext null
        manager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    }
}
