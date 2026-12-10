package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.BoonRowState
import io.github.scooper4711.chroniclekeeper.screens.BoonStatus
import io.github.scooper4711.chroniclekeeper.screens.BoonsState
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import java.io.File

/**
 * The character's boons, each with its PDF to open, share or print, under the free rewards waiting to be claimed
 * (`BoonsSection`). The sparkle on the title's line shows those while the section is folded.
 *
 * The Swift's `whenOnDevice`, which brings an iCloud file down before it opens, has no counterpart: the app keeps
 * the PDFs in its own folder. A boon's row puts the buttons under its texts, as the section is a narrow column.
 */
@Composable
fun BoonsSection(page: CharacterPageState, context: PageContext, modifier: Modifier = Modifier) {
    val boons = page.boons
    CollapsibleSection(
        boons.title, BOONS_SECTION, modifier, trailing = { ClaimSparkle(boons.claimable, BOONS_SPARKLE) }
    ) {
        boons.readyTitle?.let { ReadyToClaim(it, boons) }
        boons.emptyNote?.let { Text(it, Modifier.testTag(NO_BOONS), color = quiet()) }
        boons.rows.forEachIndexed { position, row ->
            HorizontalDivider()
            BoonRow(position, row, context)
        }
        boons.libraryNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet()) }
    }
}

/** "Ready to Claim (2)" over the rewards' list. */
@Composable
private fun ReadyToClaim(title: String, boons: BoonsState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        ClaimableRewardsList(boons.claimable, BOONS_CLAIM)
    }
}

/** One boon: its name, what it does, how many uses are left, the purchase it covers, and its PDF's state. */
@Composable
private fun BoonRow(position: Int, row: BoonRowState, context: PageContext) {
    Column(Modifier.testTag(boonRowTag(position)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(row.name)
        Text(
            row.summary, style = MaterialTheme.typography.bodySmall, color = quiet(), maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        row.usesNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet()) }
        row.usedFor?.let { UsedFor(it) }
        BoonStatusLine(position, row.status, context)
    }
}

@Composable
private fun UsedFor(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, Modifier.size(14.dp), tint = quiet())
        Text(text, style = MaterialTheme.typography.bodySmall, color = quiet())
    }
}

/** Where the PDF stands: its buttons when it is saved, else a progress mark or why there are none. */
@Composable
private fun BoonStatusLine(position: Int, status: BoonStatus, context: PageContext) {
    val small = MaterialTheme.typography.bodySmall
    when (status) {
        is BoonStatus.Saved -> BoonFileButtons(position, status.file, context)
        BoonStatus.Downloading -> {
            val label = stringResource(R.string.downloading_boons_progress)
            CircularProgressIndicator(Modifier.size(16.dp).semantics { contentDescription = label }, strokeWidth = 2.dp)
        }
        BoonStatus.NotDownloaded -> Text(stringResource(R.string.not_downloaded), style = small, color = quiet())
        BoonStatus.Unavailable -> Explained(BoonsState.UNAVAILABLE_HELP) {
            Text(stringResource(R.string.not_available_yet), style = small, color = quiet())
        }
    }
}

/** Open (in the app's viewer), Share and Print for a saved boon PDF (`BoonFileButtons`). */
@Composable
private fun BoonFileButtons(position: Int, file: File, context: PageContext) {
    val opener = context.opener
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        BoonButton(R.string.open, BoonsState.OPEN_HELP, boonOpenTag(position)) { opener.view(file) }
        BoonButton(R.string.share, BoonsState.SHARE_HELP, boonShareTag(position)) { opener.sharePdf(file) }
        BoonButton(R.string.print, BoonsState.PRINT_HELP, boonPrintTag(position)) { opener.printPdf(file) }
    }
}

@Composable
private fun BoonButton(label: Int, help: String, tag: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.testTag(tag).semantics { contentDescription = help }) { Text(stringResource(label)) }
}

/** The section's id, which keeps whether it is folded. */
const val BOONS_SECTION = "boons"

/** The tag of the note a character without boons shows. */
const val NO_BOONS = "boons.none"

fun boonRowTag(position: Int): String = "boon.row.$position"

fun boonOpenTag(position: Int): String = "boon.open.$position"

fun boonShareTag(position: Int): String = "boon.share.$position"

fun boonPrintTag(position: Int): String = "boon.print.$position"
