package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * An item's icon (`ItemIcon`). The icon pictures come with the bundle (package E1), and the Swift's first choice is
 * the picture the item table names for `itemId`; until E1 there is none to read, so every item has what the Swift
 * shows for an item without one: the equipment symbol. E1 reads the picture here.
 */
@Composable
fun ItemIcon(@Suppress("UNUSED_PARAMETER") itemId: String, modifier: Modifier = Modifier) {
    // E1: look the picture up in `ItemIconTable(itemId)` and draw it here when the bundle has it.
    Icon(shield, contentDescription = null, modifier.size(ICON_SIDE.dp), tint = quiet())
}

/** Material's "shield" symbol, which the core icons leave out. */
private val shield: ImageVector by lazy {
    ImageVector.Builder("Shield", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = PathParser()
                .parsePathString("M12,1L3,5v6c0,5.55 3.84,10.74 9,12 5.16,-1.26 9,-6.45 9,-12V5l-9,-4z").toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

private const val ICON_SIDE = 20
