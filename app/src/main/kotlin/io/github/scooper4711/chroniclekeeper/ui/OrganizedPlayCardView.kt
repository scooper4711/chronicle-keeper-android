package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.CopyNote

/**
 * The player's Organized Play ID card, drawn from its trimmed PDF, as a card with rounded corners (the Swift's
 * `OrganizedPlayCardView`). With a number, tapping it copies the number to the clipboard and a note on the card says
 * so for two seconds, and a line under it says that it can be tapped; without one it is only a picture, not a
 * disabled button, which would draw it pale. The Swift
 * reads the number and the picture's description from the card's own text; Android can't read a PDF's text before
 * Android 15, so the number comes from the account (`PlayerNumber`) and the description names it.
 */
@Composable
fun OrganizedPlayCardView(pdf: ByteArray, playerNumber: String?, modifier: Modifier = Modifier) {
    val clipboard = currentClipboard()
    val scope = rememberCoroutineScope()
    val note = remember(scope) { CopyNote(scope) }
    val copied by note.copied.collectAsStateWithLifecycle()
    val picture by rememberCardPicture(pdf)
    val copy = playerNumber?.let { number ->
        {
            clipboard.copy(number)
            note.show(number)
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.BottomCenter) {
            CardFace(picture, describedBy(playerNumber), copy)
            copied?.let { CopiedNote(it) }
        }
        copy?.let { CopyHint(it) }
    }
}

/**
 * Says that the card can be tapped, and copies too when it is tapped itself. A screen reader hears that from the card,
 * so not again here: what clears the semantics stands before the click, or the click's would stay.
 */
@Composable
private fun CopyHint(onCopy: () -> Unit) {
    Text(
        stringResource(R.string.card_copy_hint),
        Modifier.clearAndSetSemantics { }.clickable(onClick = onCopy).padding(8.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun describedBy(playerNumber: String?): String =
    if (playerNumber == null) stringResource(R.string.card_description)
    else stringResource(R.string.card_description_with_number, playerNumber)

/** The card's picture, drawn off the main thread; null until it is, and for a PDF the renderer can't draw. */
@Composable
private fun rememberCardPicture(pdf: ByteArray) = LocalContext.current.cacheDir.let { cacheFolder ->
    produceState<ImageBitmap?>(null, pdf) {
        value = null
        value = CardPicture.draw(cacheFolder, pdf)
    }
}

/** The card: 12 dp rounded corners, a hairline border and a soft shadow; a white 3.5:2 box until it is drawn. */
@Composable
private fun CardFace(picture: ImageBitmap?, description: String, onCopy: (() -> Unit)?) {
    val shape = RoundedCornerShape(CORNER_RADIUS)
    val tap = if (onCopy == null) Modifier else {
        Modifier.clickable(onClickLabel = stringResource(R.string.copy_organized_play_id), role = Role.Button) {
            onCopy()
        }
    }
    val ratio = picture?.let { it.width.toFloat() / it.height } ?: CARD_RATIO
    Box(
        Modifier.fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = SHADOW, spotColor = SHADOW)
            .border(Dp.Hairline, Color.Black.copy(alpha = 0.15f), shape)
            .background(Color.White, shape)
            .then(tap)
            .semantics { contentDescription = description }
            .testTag(CARD_FACE)
            .aspectRatio(ratio)
    ) {
        // The box says what the card is; the picture is only its look.
        picture?.let { Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

/**
 * "Copied your ID, 123456" on the card's bottom. `View.announceForAccessibility` is deprecated at Android 16, so the
 * note is a polite live region instead: TalkBack announces it when it appears, with the longer announcement as the
 * region's description.
 */
@Composable
private fun CopiedNote(number: String) {
    val announcement = stringResource(R.string.card_copied_announcement, number)
    Row(
        Modifier.padding(bottom = 10.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = announcement
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, Modifier.size(18.dp), tint = COPIED_GREEN)
        Text(stringResource(R.string.card_copied_note, number), style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * The card on its own, as the toolbar's button shows it (the Swift's `OrganizedPlayCardSheet`): a full-screen dialog
 * with the title and Done above the card, at most 560 dp wide. A full screen suits a card shown to be read out or
 * photographed better than a bottom sheet that covers part of it; Back closes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizedPlayCardSheet(pdf: ByteArray, title: String, playerNumber: String?, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(title) },
                        actions = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } }
                    )
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                    OrganizedPlayCardView(pdf, playerNumber, Modifier.widthIn(max = 560.dp))
                }
            }
        }
    }
}

/** The tag of the card's face, which the tests find. */
const val CARD_FACE = "organizedPlayCard"

private val CORNER_RADIUS = 12.dp
private const val CARD_RATIO = 3.5f / 2
private val SHADOW = Color.Black.copy(alpha = 0.25f)
private val COPIED_GREEN = Color(0xFF2E7D32)
