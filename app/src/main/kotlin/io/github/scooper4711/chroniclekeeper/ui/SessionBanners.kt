package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.DuplicateBannerState

// The notes at the top of a session's page (`UnreportedBanner`, `DuplicateBanner`).

/** At the top of an unreported session's page: where its numbers come from. */
@Composable
fun UnreportedBanner(text: String) {
    SessionBanner(text, ClockIcon, MaterialTheme.colorScheme.tertiary, Modifier.testTag(UNREPORTED_BANNER))
}

/**
 * At the top of a repeat's page (R2.12): why it counts or doesn't, and the way to say a Replay covers it, or to
 * take that back.
 */
@Composable
fun DuplicateBanner(banner: DuplicateBannerState, onUseReplay: () -> Unit, onRemoveReplay: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (banner.isReplayed) {
            SessionBanner(
                banner.text, Icons.Default.CheckCircle, MaterialTheme.colorScheme.primary,
                Modifier.testTag(DUPLICATE_BANNER)
            )
            OutlinedButton(onClick = onRemoveReplay, Modifier.testTag(REMOVE_REPLAY)) { Text(banner.actionText) }
        } else {
            // The Swift's "doc.on.doc"; Material's core icons have no copy sign (see `SessionBadge`).
            SessionBanner(
                banner.text, Icons.Default.Refresh, MaterialTheme.colorScheme.tertiary,
                Modifier.testTag(DUPLICATE_BANNER)
            )
            Button(onClick = onUseReplay, Modifier.testTag(USE_REPLAY)) { Text(banner.actionText) }
        }
    }
}

/** A symbol and a sentence on a tinted panel; the color is never the only signal, as the sentence says it all. */
@Composable
private fun SessionBanner(text: String, symbol: ImageVector, color: Color, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = TINT))
            .padding(10.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(symbol, contentDescription = null, Modifier.size(18.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The Swift's accessibility identifiers, as tags for the tests. */
const val UNREPORTED_BANNER = "unreported-banner"
const val DUPLICATE_BANNER = "duplicate-banner"
const val USE_REPLAY = "use-replay"
const val REMOVE_REPLAY = "remove-replay"

private const val TINT = 0.15f
