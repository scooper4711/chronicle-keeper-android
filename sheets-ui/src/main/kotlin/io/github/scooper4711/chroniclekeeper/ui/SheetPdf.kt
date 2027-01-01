package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File

/** A character sheet PDF on its own, over the page, in the app's PDF viewer; Back closes it. */
@Composable
fun SheetPdf(file: File, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { PdfViewer(file, file.name, onBack = onClose) }
    }
}
