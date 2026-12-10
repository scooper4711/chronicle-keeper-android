package io.github.scooper4711.chroniclekeeper.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.CharacterRowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A character's portrait, or their initials in a circle while there is no picture or it can't be decoded
 * (`PortraitView`). The picture is read and decoded off the main thread, again only when its file name changes.
 * Hidden from the screen reader, as the row says the name.
 */
@Composable
fun PortraitView(look: PortraitLook, portraits: PortraitStore, side: Dp) {
    val picture by produceState<ImageBitmap?>(null, portraits, look.fileName) {
        value = withContext(Dispatchers.IO) { decoded(portraits, look.fileName) }
    }
    Box(
        modifier = Modifier.size(side).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        val shown = picture
        if (shown != null) {
            Image(
                shown, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                look.initials,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold,
                fontSize = with(LocalDensity.current) { (side * INITIALS_SCALE).toSp() },
            )
        }
    }
}

/** What a portrait shows: the picture's file in the portrait store (empty for none), else the initials. */
data class PortraitLook(val fileName: String, val initials: String) {
    constructor(row: CharacterRowState) : this(row.portraitFileName, row.initials)

    constructor(page: CharacterPageState) : this(page.portraitFileName, page.initials)
}

/** The initials' size, as a share of the portrait's side: the Swift's. */
private const val INITIALS_SCALE = 0.4f

/** The picture in the portrait store, or null for none or one that can't be decoded. */
private fun decoded(portraits: PortraitStore, fileName: String): ImageBitmap? {
    val file = portraits.existingFile(fileName) ?: return null
    return BitmapFactory.decodeFile(file.path)?.asImageBitmap()
}
