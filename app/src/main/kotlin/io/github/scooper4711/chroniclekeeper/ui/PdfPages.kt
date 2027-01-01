package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.device.pdf.PdfPageRenderer
import io.github.scooper4711.chroniclekeeper.screens.PdfViewState
import io.github.scooper4711.chroniclekeeper.screens.PdfZoom
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Every page of a PDF file, one under the other and as wide as the window (the Swift's `SheetPageView`): a pinch
 * zooms from 1x to 4x, a drag moves a zoomed page, a double tap returns to 1x. The file opens off the main thread and
 * is closed when the pages leave the screen. `onState` hears what the file turned out to be. The zoom scales the
 * bitmaps already drawn (they are made at the window's width, at most 2048 pixels), so a deep zoom is soft rather than
 * drawn again.
 */
@Composable
fun PdfPages(file: File, modifier: Modifier = Modifier, onState: (PdfViewState) -> Unit = {}) {
    val pdf by rememberLoadedPdf(file)
    LaunchedEffect(pdf.state) { onState(pdf.state) }
    when (val loaded = pdf) {
        LoadedPdf.Loading -> Centered(modifier) { CircularProgressIndicator() }
        is LoadedPdf.Failed -> Centered(modifier) { Text(messageOf(loaded), textAlign = TextAlign.Center) }
        is LoadedPdf.Shown -> ZoomablePages(loaded.renderer, modifier)
    }
}

private fun messageOf(failed: LoadedPdf.Failed): String = (failed.state as? PdfViewState.Unreadable)?.message.orEmpty()

@Composable
internal fun rememberLoadedPdf(file: File): State<LoadedPdf> = produceState<LoadedPdf>(LoadedPdf.Loading, file) {
    // A new file: the old one's renderer is closed already, so its pages must not show while this one opens.
    value = LoadedPdf.Loading
    val loaded = LoadedPdf.open(file)
    value = loaded
    awaitDispose { (loaded as? LoadedPdf.Shown)?.renderer?.close() }
}

@Composable
private fun Centered(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun ZoomablePages(renderer: PdfPageRenderer, modifier: Modifier) {
    var zoom by remember { mutableStateOf(PdfZoom.RESET) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.clipToBounds()) {
        val width = constraints.maxWidth
        val transformable = rememberTransformableState { factor, pan, _ ->
            zoom = zoom.zoomed(factor, width.toFloat(), constraints.maxHeight.toFloat()).panned(pan.x, width.toFloat())
            if (zoom.isZoomed) scope.launch { listState.scrollBy(zoom.scrollFor(pan.y)) }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoom = PdfZoom.RESET }) }
                .transformable(transformable, canPan = { zoom.isZoomed })
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offsetX
                    translationY = zoom.offsetY
                },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items((0 until renderer.pageCount).toList(), key = { it }) { index -> Page(renderer, index, width) }
        }
    }
}

/**
 * One page: a white sheet of the page's proportions, with the drawn page in it once it is ready. A page far too tall
 * for a screen is drawn small on a shorter sheet (`PdfPageSize.NARROWEST_RATIO`). A page the device
 * can't draw (too large a bitmap for the memory left, a page the renderer fails on) stays a white sheet.
 */
@Composable
internal fun Page(renderer: PdfPageRenderer, index: Int, columnPixels: Int) {
    val drawn by produceState<ImageBitmap?>(null, renderer, index, columnPixels) {
        value = drawnOrBlank(renderer, index, columnPixels)
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(renderer.pageSizes[index].aspectRatio).background(Color.White)
    ) {
        drawn?.let {
            Image(
                it,
                contentDescription = stringResource(R.string.page_of, index + 1, renderer.pageCount),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

// Any failure but a cancellation: a page that fails to draw must not take the viewer down with it.
private suspend fun drawnOrBlank(renderer: PdfPageRenderer, index: Int, columnPixels: Int): ImageBitmap? = try {
    renderer.render(index, columnPixels).asImageBitmap()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: RuntimeException) {
    null
} catch (_: OutOfMemoryError) {
    null
}
