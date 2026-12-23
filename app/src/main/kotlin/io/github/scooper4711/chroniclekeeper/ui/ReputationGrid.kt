package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.FactionMark
import io.github.scooper4711.chroniclekeeper.screens.ReputationState
import io.github.scooper4711.chroniclekeeper.screens.ReputationTileState

/**
 * Paizo's own reputation and Fame totals, as the Summary tab shows them (`ReputationGrid`): tiles in a grid that
 * wraps, three across a phone. `sparkle` is drawn in a tile's corner for the free rewards its faction earned.
 * Folded, one line in the factions' codes ("EA 12 · GA 4 · Fame 56"), which the screen reader reads with the full
 * names; it wraps rather than hide the last standing on a narrow phone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReputationGrid(
    reputation: ReputationState,
    modifier: Modifier = Modifier,
    sparkle: @Composable BoxScope.(faction: String) -> Unit = {}
) {
    CollapsibleSection(
        stringResource(R.string.reputation), REPUTATION_SECTION, modifier,
        folded = { FoldedReputation(reputation) }
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = ReputationState.GAP
            val columns = ReputationState.columns(maxWidth.value.toInt())
            val tileWidth = (maxWidth - gap.dp * (columns - 1)) / columns
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(gap.dp),
                verticalArrangement = Arrangement.spacedBy(gap.dp),
                maxItemsInEachRow = columns
            ) {
                for (tile in reputation.tiles) {
                    ReputationTile(tile, reputation.hasStatuses, Modifier.width(tileWidth), sparkle)
                }
            }
        }
        reputation.emptyNote?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The folded section's line, or the empty note; the screen reader hears the full names. */
@Composable
private fun FoldedReputation(reputation: ReputationState) {
    val isNote = reputation.emptyNote != null
    Text(
        reputation.folded,
        style = tabular(),
        color = if (isNote) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
        modifier = Modifier.testTag(REPUTATION_FOLDED_TAG)
            .semantics { contentDescription = reputation.foldedDescription }
    )
}

/**
 * A tile: the faction's mark, faded, fills its middle, and the number, the name and the status the reputation has
 * earned ("Liked"; empty where there is none) sit centered over it. The distance to the next status is its
 * description for the screen reader, as the Swift's accessibility hint.
 */
@Composable
private fun ReputationTile(
    tile: ReputationTileState,
    hasStatuses: Boolean,
    modifier: Modifier,
    sparkle: @Composable BoxScope.(faction: String) -> Unit
) {
    val height = if (hasStatuses) TALL_TILE else SHORT_TILE
    Box(
        modifier.heightIn(min = height).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .testTag(reputationTileTag(tile.name))
            .semantics(mergeDescendants = true) { if (tile.hint.isNotEmpty()) stateDescription = tile.hint },
        contentAlignment = Alignment.Center
    ) {
        FactionWatermark(tile.mark, Modifier.size(MARK_SIZE).alpha(MARK_ALPHA))
        TileWords(tile)
        // The Swift pads 8 points; the sparkle's 48 dp touch target already keeps the symbol that far in, and more.
        Box(Modifier.align(Alignment.TopEnd)) { sparkle(tile.name) }
    }
}

@Composable
private fun TileWords(tile: ReputationTileState) {
    Column(Modifier.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            tile.number, style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = TABULAR_DIGITS),
            fontWeight = FontWeight.Bold
        )
        Text(tile.name, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        // Bold and in the text color: gray is lost over the symbol.
        if (tile.status.isNotEmpty()) {
            Text(tile.status, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * A faction's symbol (`FactionSymbol`): a star for Fame, otherwise its first letters in a circle. The Swift draws
 * Paizo's own art for each faction, which this app doesn't ship yet.
 */
@Composable
fun FactionSymbol(mark: FactionMark, modifier: Modifier = Modifier) {
    when (mark) {
        FactionMark.Fame -> Icon(Icons.Default.Star, contentDescription = null, modifier, tint = FAME_PURPLE)
        is FactionMark.Initials -> Box(
            modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                mark.letters, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/**
 * The faded mark behind a tile's words: Fame's star, or for a faction the circle of its symbol without the letters,
 * which would read as text clashing with the faction's name printed over it.
 */
@Composable
private fun FactionWatermark(mark: FactionMark, modifier: Modifier) {
    when (mark) {
        FactionMark.Fame -> FactionSymbol(mark, modifier)
        is FactionMark.Initials ->
            Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
    }
}

/** The id of the Reputation section, whose title tag is `section.reputation.toggle`. */
const val REPUTATION_SECTION = "reputation"

/** The tag of the folded section's line. */
const val REPUTATION_FOLDED_TAG = "section.reputation.folded"

/** The tag of the tile of the faction or total called `name`, which the tests find. */
fun reputationTileTag(name: String): String = "reputation.$name"

private val TALL_TILE = 136.dp
private val SHORT_TILE = 120.dp
private val MARK_SIZE = 72.dp
private const val MARK_ALPHA = 0.3f
private val FAME_PURPLE = Color(0xFF7E57C2)
