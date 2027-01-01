package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** What the Swift says on a hover, for a touch screen: a long press shows it, and TalkBack gets it elsewhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Explained(help: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (help.isEmpty()) {
        Box(modifier) { content() }
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { RichTooltip { Text(help) } },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content
    )
}
