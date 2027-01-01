package io.github.scooper4711.chroniclekeeper.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.sheetsui.R
import io.github.scooper4711.chroniclekeeper.files.FileActions
import io.github.scooper4711.chroniclekeeper.files.PickedBytes
import io.github.scooper4711.chroniclekeeper.files.PickedFile
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.ChronicleItem
import io.github.scooper4711.chroniclekeeper.screens.ChronicleSheetState
import io.github.scooper4711.chroniclekeeper.screens.FileActionResult
import io.github.scooper4711.chroniclekeeper.screens.PageFailure
import io.github.scooper4711.chroniclekeeper.screens.RemovalState
import java.io.File
import kotlinx.coroutines.launch

/**
 * A session's chronicle sheet: attach a PDF, or open, share, check or remove the one it has (`ChronicleMenu`). A PDF
 * goes through the confirmation before it is kept (R1.11). Android has no scanner, so a paper sheet is a picture
 * from the camera app (`rememberSheetSources`), and no drop. `onOpen` shows the sheet's PDF.
 */
@Composable
fun ChronicleMenu(sheet: ChronicleSheetState, screen: CharacterPageScreen, onOpen: (File) -> Unit) {
    var isOpen by rememberSaveable(sheet.sessionId) { mutableStateOf(false) }
    var asksRemoval by rememberSaveable(sheet.sessionId) { mutableStateOf(false) }
    val attach = { pdf: ByteArray -> screen.chronicle.attach(sheet.characterId, sheet.sessionId, pdf) }
    val sources = rememberSheetSources(screen, attach)
    val share = rememberSharer(screen)
    val run = { item: ChronicleItem ->
        val file = sheet.file
        when (item) {
            ChronicleItem.Open -> file?.let(onOpen)
            ChronicleItem.Share -> file?.let(share)
            ChronicleItem.Read, ChronicleItem.Check -> screen.chronicle.check(sheet.characterId, sheet.sessionId)
            ChronicleItem.Remove -> screen.chronicle.remove(sheet.characterId, sheet.sessionId)
            ChronicleItem.AttachPdf, ChronicleItem.TakePicture -> sources.open(item)
            ChronicleItem.RemoveAsking -> asksRemoval = true
        }
    }
    Box {
        OutlinedButton(onClick = { isOpen = true }, Modifier.testTag(CHRONICLE_MENU)) { Text(sheet.menuLabel) }
        ChronicleItems(sheet.itemsFor(sources.hasCamera), isOpen, onDismiss = { isOpen = false }) { item ->
            isOpen = false
            run(item)
        }
    }
    val removal = sheet.removal
    if (asksRemoval && removal != null) RemovalDialog(removal, sheet, screen) { asksRemoval = false }
}

/** The sheet's menu, open or closed: the way to add a sheet for a new session draws the same one. */
@Composable
fun ChronicleItems(
    items: List<ChronicleItem>,
    isOpen: Boolean,
    onDismiss: () -> Unit,
    onChoose: (ChronicleItem) -> Unit
) {
    DropdownMenu(expanded = isOpen, onDismissRequest = onDismiss) {
        for (item in items) {
            DropdownMenuItem(
                text = { Text(item.title) },
                onClick = { onChoose(item) },
                modifier = Modifier.testTag(chronicleItemTag(item))
            )
        }
    }
}

/**
 * Chooses a PDF with the document picker (no permission: the system hands the one file over) and gives its bytes to
 * `onPicked`; a file that can't be read shows in the status bar. Returns what opens the picker.
 */
@Composable
fun rememberPdfPicker(screen: CharacterPageScreen, onPicked: (ByteArray) -> Unit): () -> Unit {
    val android = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = PickedFile.nameOf(android.contentResolver, uri)
            when (val picked = PickedFile.read(android.contentResolver, uri)) {
                is PickedBytes.Bytes -> onPicked(picked.data)
                PickedBytes.Unreadable -> screen.reportFailure(PageFailure.SheetUnreadable, name)
                PickedBytes.TooLarge -> screen.reportFailure(PageFailure.TooLarge, name)
            }
        }
    }
    return { launcher.launch(PDF_TYPES) }
}

/** Offers the sheet to the apps that take a file to send on; what can't be done shows in the status bar. */
@Composable
private fun rememberSharer(screen: CharacterPageScreen): (File) -> Unit {
    val android = LocalContext.current
    return { file ->
        if (FileActions(android).share(file) != FileActionResult.DONE) {
            screen.reportFailure(PageFailure.ChronicleNotHandedOn)
        }
    }
}

/**
 * Asks what to do with an unreported sheet the user removes (`UnreportedRemoval`): delete it, or attach it to an
 * adventure paizo.com does list, which keeps its gold, corrections and purchases.
 */
@Composable
private fun RemovalDialog(
    removal: RemovalState,
    sheet: ChronicleSheetState,
    screen: CharacterPageScreen,
    onClose: () -> Unit
) {
    var choosing by rememberSaveable(sheet.sessionId) { mutableStateOf(false) }
    if (choosing) {
        AdventureChooser(removal, onClose) { screen.chronicle.attachTo(sheet.characterId, sheet.sessionId, it) }
        return
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(RemovalState.TITLE) },
        text = { Text(removal.message) },
        confirmButton = {
            TextButton(
                onClick = {
                    onClose()
                    screen.chronicle.delete(sheet.characterId, sheet.sessionId)
                },
                modifier = Modifier.testTag(CHRONICLE_DELETE)
            ) { Text(RemovalState.DELETE, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            if (removal.offersAttaching) {
                TextButton(onClick = { choosing = true }, Modifier.testTag(CHRONICLE_ATTACH_TO)) {
                    Text(RemovalState.ATTACH)
                }
            }
            TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
        }
    )
}

/** The character's reported adventures that have no chronicle sheet, to attach an unreported sheet to one. */
@Composable
private fun AdventureChooser(removal: RemovalState, onClose: () -> Unit, onChoose: (String) -> Unit) {
    val formats = rememberDayFormats()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(RemovalState.CHOOSER_TITLE) },
        text = {
            LazyColumn {
                items(removal.choices, key = { it.sessionId }) { choice ->
                    Box(
                        Modifier.fillMaxWidth().clickable {
                            onClose()
                            onChoose(choice.sessionId)
                        }.padding(vertical = 8.dp).testTag(CHRONICLE_CHOICE)
                    ) {
                        Column {
                            Text(choice.title)
                            choice.day?.let { Text(formats.abbreviated.format(it), color = quiet()) }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } }
    )
}

fun chronicleItemTag(item: ChronicleItem): String = "chronicle-item.${item.name}"

/** What the document picker offers: PDFs. */
private val PDF_TYPES = arrayOf("application/pdf")

const val CHRONICLE_MENU = "chronicle-sheet-menu"
const val CHRONICLE_DELETE = "chronicle-delete"
const val CHRONICLE_ATTACH_TO = "chronicle-attach-to"
const val CHRONICLE_CHOICE = "chronicle-choice"
