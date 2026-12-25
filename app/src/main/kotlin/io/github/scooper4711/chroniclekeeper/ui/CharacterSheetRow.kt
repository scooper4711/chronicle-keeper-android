package io.github.scooper4711.chroniclekeeper.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.files.PickedBytes
import io.github.scooper4711.chroniclekeeper.files.PickedFile
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.CharacterSheetText
import io.github.scooper4711.chroniclekeeper.screens.PageFailure
import io.github.scooper4711.chroniclekeeper.screens.SheetLinks
import io.github.scooper4711.chroniclekeeper.screens.SheetState
import kotlinx.coroutines.launch

/**
 * The character's sheet (R3.3, #82): a link or a file, whichever was given last (`CharacterSheetRow`). Empty, it takes
 * a pasted link or a chosen file; a link shows its site, a file its name, kind and the day it was added. Replacing or
 * removing a file asks first. Chronicle Keeper is the record: it never takes its data from the sheet. Dropping a link
 * or a file on the row is left out.
 */
@Composable
fun CharacterSheetRow(page: CharacterPageState, context: PageContext, modifier: Modifier = Modifier) {
    var isEditingLink by rememberSaveable(page.id) { mutableStateOf(false) }
    val chooseFile = rememberSheetPicker(page, context)
    Column(modifier.fillMaxWidth().testTag(CHARACTER_SHEET_ROW), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.character_sheet), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when (val sheet = page.sheet) {
            is SheetState.Stored -> FileRow(sheet.file, page, context, chooseFile)
            is SheetState.Link ->
                if (isEditingLink) LinkField(page, context, sheet.address) { isEditingLink = false }
                else LinkRow(sheet, page, context, LinkRowActions(chooseFile) { isEditingLink = true })
            is SheetState.Empty -> EmptyRow(page, context, sheet, chooseFile)
        }
    }
    ReplaceDialog(page, context)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyRow(page: CharacterPageState, context: PageContext, sheet: SheetState.Empty, chooseFile: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        LinkField(page, context, sheet.link, Modifier.weight(1f)) {}
        OutlinedButton(onClick = chooseFile) { Text(stringResource(R.string.choose_file)) }
    }
    // The Swift's help on the button, which has no hover here.
    Text(
        stringResource(R.string.choose_file_help), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * The link as the user types it. It is saved when the field loses focus or the keyboard says Done, not with each key
 * as the Swift does: each save writes the settings.
 */
@Composable
private fun LinkField(
    page: CharacterPageState,
    context: PageContext,
    link: String,
    modifier: Modifier = Modifier,
    onSaved: () -> Unit
) {
    val typed = rememberSaveable(page.id, link) { mutableStateOf(link) }
    var text by typed
    var hadFocus by remember { mutableStateOf(false) }
    // Compose doesn't promise a field that goes away its loss of focus: leaving the page, or picking another
    // character beside it, saves what was typed. The effect holds this page's own text, which a new page replaces.
    DisposableEffect(page.id, typed) {
        val id = page.id
        onDispose { context.screen.useSheetLink(id, typed.value) }
    }
    // An app swiped away in the background gets no chance to save (#160). An emptied field may be about to get another
    // address, so the link stays until the field is left.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (text.isNotBlank()) context.screen.useSheetLink(page.id, text)
    }
    val save = {
        context.screen.useSheetLink(page.id, text)
        onSaved()
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        label = { Text(stringResource(R.string.character_sheet_link)) },
        placeholder = { Text(stringResource(R.string.character_sheet_link_prompt)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { save() }),
        modifier = modifier.testTag(CHARACTER_SHEET_LINK).onFocusChanged {
            if (hadFocus && !it.isFocused) save()
            hadFocus = it.isFocused
        }
    )
}

/** What a link's menu can do besides removing it: swap it for a file, or edit the address. */
private class LinkRowActions(val chooseFile: () -> Unit, val editLink: () -> Unit)

@Composable
private fun LinkRow(sheet: SheetState.Link, page: CharacterPageState, context: PageContext, actions: LinkRowActions) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(sheet.site, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            if (sheet.canOpen) {
                OutlinedButton(onClick = { context.opener.open(sheet) }) { Text(stringResource(R.string.open)) }
            }
            SheetMenu {
                Item(R.string.edit_link, actions.editLink)
                Item(R.string.choose_file_instead, actions.chooseFile)
                Item(R.string.remove, { context.screen.removeSheetLink(page.id) }, isDestructive = true)
            }
        }
        if (!sheet.canOpen) {
            Text(
                SheetLinks.CANT_OPEN, Modifier.testTag(CANT_OPEN_LINK), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun FileRow(file: CharacterSheetFile, page: CharacterPageState, context: PageContext, chooseFile: () -> Unit) {
    val day = remember { DatePatterns.abbreviatedDay() }
    val isPdf = file.kind == CharacterSheetFile.Kind.Pdf
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(file.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(
                CharacterSheetText.caption(file, day), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(onClick = { context.opener.open(page.sheet) }) {
            Text(stringResource(if (isPdf) R.string.open else R.string.share))
        }
        SheetMenu {
            Item(R.string.replace_file, chooseFile)
            Item(R.string.share, { context.opener.share(file) })
            Item(R.string.remove_file, { context.screen.proposeSheetRemoval(page.id) }, isDestructive = true)
        }
    }
}

/** The change that waits for a yes: what it replaces or removes, then the Swift's words for its buttons. */
@Composable
private fun ReplaceDialog(page: CharacterPageState, context: PageContext) {
    val pending by context.screen.pending.collectAsStateWithLifecycle()
    val change = pending?.takeIf { it.characterId == page.id }?.change ?: return
    val file = (page.sheet as? SheetState.Stored)?.file
    val day = remember { DatePatterns.abbreviatedDay() }
    AlertDialog(
        onDismissRequest = context.screen::cancel,
        title = { Text(change.title) },
        text = { Text(file?.let { CharacterSheetText.replacedFile(it, day) }.orEmpty()) },
        confirmButton = {
            TextButton(onClick = context.screen::confirm, Modifier.testTag(CONFIRM_SHEET_CHANGE)) {
                Text(change.button, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = context.screen::cancel) { Text(stringResource(R.string.cancel)) } }
    )
}

/**
 * Chooses a PDF or a Foundry export with the document picker and hands it to the page's screen, which asks before it
 * replaces a file. The document is read off the main thread. Returns what opens the picker.
 */
@Composable
private fun rememberSheetPicker(page: CharacterPageState, context: PageContext): () -> Unit {
    val android = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = PickedFile.nameOf(android.contentResolver, uri)
            when (val picked = PickedFile.read(android.contentResolver, uri)) {
                is PickedBytes.Bytes -> context.screen.chooseSheetFile(page.id, name, picked.data)
                PickedBytes.Unreadable -> context.screen.reportFailure(PageFailure.SheetUnreadable, name)
                PickedBytes.TooLarge -> context.screen.reportFailure(PageFailure.TooLarge, name)
            }
        }
    }
    return { launcher.launch(SHEET_TYPES) }
}

/**
 * The kinds `CharacterSheetFile.Kind` accepts: a PDF, or a Foundry export, which is JSON. Some providers call a
 * downloaded `.json` file `application/octet-stream`, so that is offered too; the name decides, and the page's
 * screen refuses any other file with a message.
 */
private val SHEET_TYPES = arrayOf("application/pdf", "application/json", "application/octet-stream")

/** The "more" menu of a sheet's row. */
@Composable
private fun SheetMenu(items: @Composable SheetMenuScope.() -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.more_for_character_sheet)
    IconButton(onClick = { isOpen = true }, Modifier.testTag(SHEET_MENU)) {
        Icon(Icons.Default.MoreVert, contentDescription = label)
    }
    DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
        SheetMenuScope { isOpen = false }.items()
    }
}

private class SheetMenuScope(private val close: () -> Unit) {
    @Composable
    fun Item(label: Int, onClick: () -> Unit, isDestructive: Boolean = false) {
        val color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        DropdownMenuItem(
            text = { Text(stringResource(label), color = color) },
            onClick = {
                close()
                onClick()
            }
        )
    }
}

/** The tags the tests find. */
const val CHARACTER_SHEET_ROW = "character-sheet-row"
const val CHARACTER_SHEET_LINK = "character-sheet-link"
const val CANT_OPEN_LINK = "character-sheet-cant-open"
const val CONFIRM_SHEET_CHANGE = "character-sheet-confirm"
const val SHEET_MENU = "character-sheet-menu"
