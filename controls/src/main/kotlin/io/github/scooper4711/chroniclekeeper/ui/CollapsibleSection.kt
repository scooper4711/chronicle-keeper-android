package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.controls.R
import io.github.scooper4711.chroniclekeeper.screens.Folds

/**
 * A section of the character's page with a title that folds it away (`CollapsibleSection`). Whether it is folded is
 * kept per section `id` for every character and across launches, as the Swift's user defaults keep it (#98).
 *
 * The title is one button for the screen reader, saying whether the section is expanded or collapsed. Both slots stay
 * while the section is folded: `badge` is drawn right after the title, such as the boons' sparkle; `trailing` at the
 * end of the title's line, such as the ledger's balance (the Swift's `CollapsibleSection` header). Without a badge
 * the title's button fills the line up to `trailing`, so a tap anywhere there folds the section. `folded` is drawn
 * instead of the content while the section is folded, such as Reputation's line of faction codes; without it a
 * folded section is its title alone. At the largest text `trailing` goes under the title, which has no room beside it.
 */
@Composable
fun CollapsibleSection(
    title: String,
    id: String,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    folded: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    // Read from the store whenever the section is made, so a section drawn again in another column of a wider page
    // keeps its fold (#98).
    val folds = rememberFolds(PreferenceFolds.SECTIONS)
    var isCollapsed by remember(folds, id) { mutableStateOf(folds.isFolded(Folds.sectionKey(id))) }
    val isLarge = isLargeText()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionToggle(title, id, isCollapsed, Modifier.weight(1f, fill = badge == null)) {
                isCollapsed = !isCollapsed
                folds.setFolded(Folds.sectionKey(id), isCollapsed)
            }
            badge?.invoke()
            if (!isLarge) trailing?.invoke()
        }
        if (isLarge) trailing?.invoke()
        if (!isCollapsed) content() else folded?.invoke()
    }
}

/** The tag of a section's title button, `section.<id>.toggle`, which the tests find. */
fun sectionToggleTag(id: String): String = "section.$id.toggle"

@Composable
private fun SectionToggle(
    title: String,
    id: String,
    isCollapsed: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    val turn by animateFloatAsState(if (isCollapsed) 0f else OPEN_DEGREES, label = "chevron")
    val state = stringResource(if (isCollapsed) R.string.collapsed else R.string.expanded)
    val action = stringResource(if (isCollapsed) R.string.shows_section else R.string.hides_section)
    Row(
        modifier.heightIn(min = 48.dp).testTag(sectionToggleTag(id))
            .clickable(onClickLabel = action, role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                stateDescription = state
                // So a screen reader can move through the page by its sections (#98).
                heading()
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            modifier = Modifier.size(20.dp).rotate(turn),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

private const val OPEN_DEGREES = 90f
