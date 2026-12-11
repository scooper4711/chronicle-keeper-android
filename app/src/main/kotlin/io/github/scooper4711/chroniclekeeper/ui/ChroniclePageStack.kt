package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.ChroniclePages
import java.io.File

/**
 * The sheet's first pages drawn under its details (`ChroniclePages`, `ChroniclePageImages`); a tap opens the sheet
 * itself, to zoom, share or print. The file is opened and its pages drawn off the main thread, through the renderer
 * the viewer uses.
 */
@Composable
fun ChroniclePageStack(file: File, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val pdf by rememberLoadedPdf(file)
    when (val loaded = pdf) {
        LoadedPdf.Loading -> Box(modifier.fillMaxWidth().heightIn(min = LOADING_HEIGHT), Alignment.Center) {
            CircularProgressIndicator()
        }
        is LoadedPdf.Failed -> Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ChroniclePages.UNREADABLE, color = quiet())
            OutlinedButton(onClick = onOpen) { Text(ChroniclePages.OPEN_SHEET) }
        }
        is LoadedPdf.Shown -> Pages(loaded, onOpen, modifier)
    }
}

@Composable
private fun Pages(loaded: LoadedPdf.Shown, onOpen: () -> Unit, modifier: Modifier) {
    val renderer = loaded.renderer
    val label = ChroniclePages.LABEL
    val hint = ChroniclePages.HINT
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = constraints.maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.clickable(onClickLabel = hint, role = Role.Button, onClick = onOpen)
                    .semantics { contentDescription = label; stateDescription = hint }
                    .testTag(CHRONICLE_PAGES),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (index in 0 until ChroniclePages.shown(renderer.pageCount)) Page(renderer, index, width)
            }
            ChroniclePages.moreNote(renderer.pageCount)?.let {
                Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = quiet())
            }
        }
    }
}

const val CHRONICLE_PAGES = "chronicle-sheet-pages"
private val LOADING_HEIGHT = 120.dp
