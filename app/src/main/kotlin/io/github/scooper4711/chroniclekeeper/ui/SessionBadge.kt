package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.RowBadge

/**
 * A symbol and a word in a tinted capsule: a session paizo.com doesn't list yet (a clock), a repeat no Replay covers
 * and a repeat a Replay covers (R1.14, R2.12). Its full meaning goes to TalkBack and a long press, so the color is
 * never the only signal.
 */
@Composable
fun SessionBadge(badge: RowBadge) {
    val color = if (badge == RowBadge.Replay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val meaning = "${badge.text}. ${badge.help}"
    Explained(badge.help) {
        Row(
            Modifier.clip(CircleShape).background(color.copy(alpha = TINT)).padding(horizontal = 6.dp, vertical = 2.dp)
                .semantics(mergeDescendants = true) { contentDescription = meaning },
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(symbolOf(badge), contentDescription = null, Modifier.size(12.dp), tint = color)
            Text(
                badge.text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color
            )
        }
    }
}

/** The Swift's clock, "doc.on.doc" and "checkmark.circle"; Material's core icons have no copy sign: a loop instead. */
private fun symbolOf(badge: RowBadge): ImageVector = when (badge) {
    RowBadge.Unreported -> ClockIcon
    RowBadge.Repeat -> Icons.Default.Refresh
    RowBadge.Replay -> Icons.Default.CheckCircle
}

private const val TINT = 0.15f
