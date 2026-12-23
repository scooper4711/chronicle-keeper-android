package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * An item's icon (`ItemIcon`): the picture the item table names for `itemId`. An item without one and a custom item
 * have the equipment symbol. Only decoration: the item's name is beside it.
 */
@Composable
fun ItemIcon(itemId: String, modifier: Modifier = Modifier) {
    val icons = LocalItemIcons.current
    val picture = remember(icons, itemId) { icons.picture(itemId) }
    if (picture != null) {
        Image(picture, contentDescription = null, modifier.size(ICON_SIDE.dp), filterQuality = FilterQuality.High)
    } else {
        Icon(shield, contentDescription = null, modifier.size(ICON_SIDE.dp), tint = quiet())
    }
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
