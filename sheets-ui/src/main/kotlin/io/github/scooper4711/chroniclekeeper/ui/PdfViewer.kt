package io.github.scooper4711.chroniclekeeper.ui

import android.print.PrintDocumentInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.scooper4711.chroniclekeeper.sheetsui.R
import io.github.scooper4711.chroniclekeeper.files.FileActions
import io.github.scooper4711.chroniclekeeper.screens.FileActionResult
import io.github.scooper4711.chroniclekeeper.screens.PdfText
import io.github.scooper4711.chroniclekeeper.screens.PdfViewState
import java.io.File
import kotlinx.coroutines.launch

/** What the three actions are called to the screen reader: the caller says what its PDF is (a boon, a sheet). */
data class PdfActionDescriptions(val open: String, val share: String, val print: String)

/** The descriptions of a PDF with nothing special about it. */
@Composable
fun defaultPdfDescriptions(): PdfActionDescriptions = PdfActionDescriptions(
    open = stringResource(R.string.open_description),
    share = stringResource(R.string.share_description),
    print = stringResource(R.string.print_description)
)

/**
 * A full-window view of a PDF file, in place of Quick Look: `title` and Back in the top bar, then the pages, and
 * Open (in another app), Share and Print. Back, the navigation icon and the system's gesture all call `onBack`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewer(
    file: File,
    title: String,
    onBack: () -> Unit,
    descriptions: PdfActionDescriptions = defaultPdfDescriptions()
) {
    val snackbar = remember { SnackbarHostState() }
    val handOff = rememberHandOff(file, title, snackbar)
    var state by remember { mutableStateOf<PdfViewState>(PdfViewState.Loading) }
    // Only a file shown as pages is handed on: another app or the printer would get nothing it can read.
    val ready = state.canHandOn
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    ActionButton(stringResource(R.string.open), descriptions.open, ready, handOff::open)
                    ActionButton(stringResource(R.string.share), descriptions.share, ready, handOff::share)
                    ActionButton(stringResource(R.string.print), descriptions.print, ready) {
                        handOff.print(state.pageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PdfPages(file, Modifier.fillMaxSize(), onState = { state = it })
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
    }
}

/** Hands the file on to another app or the printer, and says in the snackbar what couldn't be done. */
private class HandOff(
    private val file: File,
    private val title: String,
    private val actions: FileActions,
    private val report: (FileActionResult) -> Unit
) {
    fun open() = report(actions.open(file))

    fun share() = report(actions.share(file))

    fun print(pageCount: Int) = report(actions.print(file, title, pageCount))
}

@Composable
private fun rememberHandOff(file: File, title: String, snackbar: SnackbarHostState): HandOff {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context, file, title) {
        HandOff(file, title, FileActions(context)) { result ->
            val message = PdfText.message(result)
            if (message.isNotEmpty()) scope.launch { snackbar.showSnackbar(message) }
        }
    }
}

@Composable
private fun ActionButton(label: String, description: String, isEnabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick, Modifier.semantics { contentDescription = description }, enabled = isEnabled) { Text(label) }
}
