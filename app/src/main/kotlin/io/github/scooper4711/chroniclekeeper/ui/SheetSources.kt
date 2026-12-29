package io.github.scooper4711.chroniclekeeper.ui

import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import io.github.scooper4711.chroniclekeeper.device.card.TemporaryCards
import io.github.scooper4711.chroniclekeeper.device.image.SheetPictures
import io.github.scooper4711.chroniclekeeper.files.PdfFolders
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.ChronicleItem
import io.github.scooper4711.chroniclekeeper.screens.PageFailure
import java.io.File
import kotlinx.coroutines.launch

/** Where a chronicle sheet can come from on this device (`ChronicleItem.adding`), and what opens each. */
class SheetSources(val hasCamera: Boolean, private val pickPdf: () -> Unit, private val takePicture: () -> Unit) {
    fun open(item: ChronicleItem) = if (item == ChronicleItem.TakePicture) takePicture() else pickPdf()
}

/** The document picker and the camera app; `onPdf` takes the PDF of either, for the confirmation. */
@Composable
fun rememberSheetSources(screen: CharacterPageScreen, onPdf: (ByteArray) -> Unit): SheetSources {
    val packages = LocalContext.current.packageManager
    return SheetSources(
        hasCamera = remember(packages) { packages.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) },
        pickPdf = rememberPdfPicker(screen, onPdf),
        takePicture = rememberPictureTaker(screen, onPdf)
    )
}

/**
 * Takes a picture of a paper sheet with the camera app and gives `onPdf` the PDF made of it (`SheetPictures`). The
 * camera app writes to the one file this app hands it, so the app needs no camera permission; declaring one would
 * make Android refuse the request. The file's name outlives a rotation, and the process while the camera is open.
 */
@Composable
private fun rememberPictureTaker(screen: CharacterPageScreen, onPdf: (ByteArray) -> Unit): () -> Unit {
    val android = LocalContext.current
    val pictures = remember(android) { SheetPictures(android.cacheDir) }
    val scope = rememberCoroutineScope()
    var waiting by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { isTaken ->
        val file = waiting?.let(::File) ?: return@rememberLauncherForActivityResult
        waiting = null
        if (!isTaken) {
            TemporaryCards.discard(file)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val pdf = pictures.taken(file)
            if (pdf.isEmpty()) screen.reportFailure(PageFailure.PictureNotKept) else onPdf(pdf)
        }
    }
    return {
        val file = pictures.newFile()
        if (file == null) screen.reportFailure(PageFailure.PictureNotKept) else try {
            waiting = file.path
            camera.launch(FileProvider.getUriForFile(android, PdfFolders.authority(android.packageName), file))
        } catch (_: ActivityNotFoundException) {
            waiting = null
            TemporaryCards.discard(file)
            screen.reportFailure(PageFailure.NoCamera)
        }
    }
}
