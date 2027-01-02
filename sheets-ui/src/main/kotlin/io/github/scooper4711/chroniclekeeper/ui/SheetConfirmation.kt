package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.device.card.TemporaryCards
import io.github.scooper4711.chroniclekeeper.screens.SheetConfirmationState
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

/**
 * The confirmation (`SheetConfirmation`): the sheet's page beside the fields the user types its values into, or the
 * fields below the page on a narrow screen, with Cancel and Keep above. Nothing is read from the sheet: the page is
 * there to copy the values from. Turning the page turns what is shown only; the sheet is kept as it came, since
 * nothing reads it (the Swift turns the file, to read it again).
 */
@Composable
fun SheetConfirmation(state: SheetConfirmationState, actions: SheetConfirmationActions) {
    Column(Modifier.fillMaxSize()) {
        ConfirmationBar(state, actions)
        HorizontalDivider()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth >= SIDE_BY_SIDE_WIDTH.dp) {
                Row(Modifier.fillMaxSize()) {
                    SheetPageView(state, Modifier.weight(1f).fillMaxHeight())
                    VerticalDivider()
                    SheetFieldsView(state, actions, Modifier.width(FIELDS_WIDTH.dp).fillMaxHeight())
                }
            } else {
                val fieldsHeight = maxHeight * FIELDS_SHARE
                Column(Modifier.fillMaxSize()) {
                    SheetPageView(state, Modifier.weight(1f).fillMaxWidth())
                    HorizontalDivider()
                    SheetFieldsView(state, actions, Modifier.fillMaxWidth().height(fieldsHeight))
                }
            }
        }
    }
}

@Composable
private fun ConfirmationBar(state: SheetConfirmationState, actions: SheetConfirmationActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(actions.cancel, Modifier.testTag(CONFIRMATION_CANCEL)) { Text(state.cancelText) }
        Text(
            state.title, Modifier.weight(1f).testTag(CONFIRMATION_TITLE),
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center
        )
        Button(actions.keep, Modifier.testTag(CONFIRMATION_KEEP), enabled = state.canKeep) { Text(state.keepText) }
    }
}

/** The sheet's pages, zoomable as in the viewer, with the turn buttons over them. */
@Composable
private fun SheetPageView(state: SheetConfirmationState, modifier: Modifier) {
    var turns by rememberSaveable(state.sessionId) { mutableIntStateOf(0) }
    val file = rememberTemporaryCopy(state.pdf)
    Box(modifier.clipToBounds().semantics { contentDescription = SHEET_PAGE_LABEL }.testTag(SHEET_PAGE)) {
        file?.let { copy -> TurnedPages(copy, turns) }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(12.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TurnButton(ROTATE_LEFT_SYMBOL, ROTATE_LEFT) { turns = (turns + TURNS - 1) % TURNS }
            TurnButton(ROTATE_RIGHT_SYMBOL, ROTATE_RIGHT) { turns = (turns + 1) % TURNS }
        }
    }
}

/**
 * The pages turned by quarter turns. A turn is drawn after layout, so a sideways page is laid out in the box's
 * shape with its sides swapped and then turned, which makes it fill the box instead of keeping the upright shape.
 */
@Composable
private fun BoxScope.TurnedPages(copy: File, turns: Int) {
    BoxWithConstraints(Modifier.matchParentSize()) {
        val sideways = turns % 2 == 1
        val size = if (sideways) Modifier.requiredSize(maxHeight, maxWidth) else Modifier.fillMaxSize()
        PdfPages(copy, Modifier.align(Alignment.Center).then(size).graphicsLayer { rotationZ = turns * QUARTER_TURN })
    }
}

@Composable
private fun TurnButton(symbol: String, label: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.semantics { contentDescription = label }) {
        Text(symbol, style = MaterialTheme.typography.titleLarge)
    }
}

/**
 * The sheet's bytes in a file for the renderer, in the cache folder's root under the prefix the next start sweeps
 * (`TemporaryCards`), deleted when the confirmation closes. Null while it is written, or when it can't be.
 */
@Suppress("kotlin:S899") // A copy that can't be deleted now is swept at the next start.
@Composable
private fun rememberTemporaryCopy(pdf: ByteArray): File? {
    val cache = LocalContext.current.cacheDir
    val copy by produceState<File?>(null, pdf) {
        // The holder is set inside the block, before withContext can throw on a close that came during the write
        // (its result is dropped then), so finally deletes the copy on every path.
        val made = AtomicReference<File?>()
        try {
            withContext(Dispatchers.IO) { made.set(written(cache, pdf)) }
            value = made.get()
            awaitCancellation()
        } finally {
            made.get()?.delete()
        }
    }
    return copy
}

private fun written(cacheFolder: File, pdf: ByteArray): File? {
    val file = try {
        File.createTempFile(TemporaryCards.SHEET_PREFIX, TemporaryCards.SUFFIX, cacheFolder)
    } catch (_: IOException) {
        return null
    }
    return try {
        file.writeBytes(pdf)
        file
    } catch (_: IOException) {
        // A half-written copy of a personal sheet mustn't stay behind.
        TemporaryCards.discard(file)
        null
    }
}

/** The sheet's fields in a column that scrolls (`SheetFields`). */
@Composable
private fun SheetFieldsView(state: SheetConfirmationState, actions: SheetConfirmationActions, modifier: Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SheetFieldList(state, actions)
    }
}

const val SHEET_PAGE = "sheet-page"
const val SHEET_PAGE_LABEL = "The chronicle sheet"
const val ROTATE_LEFT = "Rotate Left"
const val ROTATE_RIGHT = "Rotate Right"

private const val ROTATE_LEFT_SYMBOL = "\u21BA"
private const val ROTATE_RIGHT_SYMBOL = "\u21BB"
private const val SIDE_BY_SIDE_WIDTH = 640
private const val FIELDS_WIDTH = 300
private const val FIELDS_SHARE = 0.45f
private const val TURNS = 4
private const val QUARTER_TURN = 90f
