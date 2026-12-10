package io.github.scooper4711.chroniclekeeper.ui

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.screens.ClaimText
import io.github.scooper4711.chroniclekeeper.screens.ClaimableRewardRowState
import io.github.scooper4711.chroniclekeeper.screens.SparkleMotion

/** What opens paizo.com's Boons tab in the browser: the claim button's action, given by the page's owner. */
val LocalClaimOpener = compositionLocalOf<() -> Unit> { {} }

/**
 * The sign that free rewards are waiting on paizo.com (`ClaimSparkle`): a sparkle that says which to TalkBack and,
 * on a tap, opens a dialog that lists them with the way to paizo.com (the Swift's popover, which a phone shows as a
 * sheet; a dialog is Android's counterpart). It shows nothing when there are none. `tag` names the button for tests.
 */
@Composable
fun ClaimSparkle(rewards: List<ClaimableReward>, tag: String, modifier: Modifier = Modifier) {
    if (rewards.isEmpty()) return
    var showsRewards by rememberSaveable { mutableStateOf(false) }
    val summary = ClaimText.summary(rewards)
    Box(
        modifier.size(TOUCH_SIDE).testTag(tag)
            .clickable(onClickLabel = ClaimText.SPARKLE_HINT, role = Role.Button) { showsRewards = true }
            .semantics { contentDescription = summary },
        contentAlignment = Alignment.Center
    ) {
        SparkleSymbol(Modifier.size(SYMBOL_SIDE))
    }
    if (showsRewards) {
        AlertDialog(
            onDismissRequest = { showsRewards = false },
            confirmButton = { TextButton({ showsRewards = false }) { Text(stringResource(R.string.done)) } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).testTag(CLAIM_POPUP)) {
                    ClaimableRewardsList(rewards, CLAIM_POPUP)
                }
            }
        )
    }
}

/**
 * Rewards a character may claim, each with what it does and why it is free now, and the way to paizo.com
 * (`ClaimableRewardsList`). `tagPrefix` names the parts for tests: `<prefix>.row.<n>` and `<prefix>.button`.
 */
@Composable
fun ClaimableRewardsList(rewards: List<ClaimableReward>, tagPrefix: String, modifier: Modifier = Modifier) {
    val claim = LocalClaimOpener.current
    Column(modifier.testTag(claimListTag(tagPrefix)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rewards.forEachIndexed { position, reward -> ClaimableRewardRow(position, reward, tagPrefix) }
        FilledTonalButton(
            claim,
            Modifier.testTag(claimButtonTag(tagPrefix)).semantics { stateDescription = ClaimText.CLAIM_HELP }
        ) { Text(ClaimText.CLAIM_BUTTON) }
        Text(ClaimText.HOW_TO_CLAIM, style = MaterialTheme.typography.bodySmall, color = quiet())
    }
}

/** One reward, or an adventure's lettered boons with the note that only one of them was earned. */
@Composable
private fun ClaimableRewardRow(position: Int, reward: ClaimableReward, tagPrefix: String) {
    val row = ClaimableRewardRowState.of(reward)
    val small = MaterialTheme.typography.bodySmall
    Row(
        Modifier.testTag(claimRowTag(tagPrefix, position)).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SparkleSymbol(Modifier.size(SYMBOL_SIDE).clearAndSetSemantics {}, isStill = true)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.title)
            for (description in row.descriptions) Text(description, style = small, color = quiet())
            row.choiceNote?.let { Text(it, style = small, color = quiet()) }
            Text(row.reason, style = small)
        }
    }
}

/**
 * The sparkle itself (`SparkleSymbol`), which breathes, fading and coming back at the pace of someone asleep, unless
 * the device reduces motion. `isStill` holds it still where many show at once, as in the sidebar.
 */
@Composable
fun SparkleSymbol(modifier: Modifier = Modifier, isStill: Boolean = false) {
    val scale = rememberAnimatorScale()
    if (SparkleMotion.isStill(isStill, scale)) {
        Canvas(modifier) { drawSparkle() }
    } else {
        BreathingSparkle(modifier)
    }
}

@Composable
private fun BreathingSparkle(modifier: Modifier) {
    val opacity = breathingOpacity()
    // Read in the draw phase, not in composition: a breath redraws the layer only, not every row around it.
    Canvas(modifier.graphicsLayer { alpha = opacity.value }) { drawSparkle() }
}

@Composable
private fun breathingOpacity(): State<Float> {
    val transition = rememberInfiniteTransition(label = "sparkle")
    return transition.animateFloat(
        initialValue = 1f,
        targetValue = SparkleMotion.FAINTEST,
        animationSpec = infiniteRepeatable(
            tween(SparkleMotion.BREATH_MILLIS / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse
        ),
        label = "breath"
    )
}

/** The device's animation speed, which is 0 where the user removed animations; read as the sparkle first shows. */
@Composable
private fun rememberAnimatorScale(): Float {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
}

/** Two four-pointed stars, a large one and a small one above it, as the Swift's "sparkles" symbol has. */
private fun DrawScope.drawSparkle() {
    val side = size.minDimension
    drawStar(Offset(side * 0.40f, side * 0.60f), side * 0.40f)
    drawStar(Offset(side * 0.78f, side * 0.22f), side * 0.20f)
}

private fun DrawScope.drawStar(center: Offset, radius: Float) {
    val star = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(star, GOLD)
}

/** Dark enough to read on a light background, which a plain yellow isn't. */
private val GOLD = Color(red = 0.85f, green = 0.58f, blue = 0f)

private val TOUCH_SIDE = 48.dp
private val SYMBOL_SIDE = 20.dp

/** The tag of the dialog's list, which the sparkle opens. */
const val CLAIM_POPUP = "claim.popup"

fun claimListTag(prefix: String): String = "$prefix.list"

fun claimRowTag(prefix: String, position: Int): String = "$prefix.row.$position"

fun claimButtonTag(prefix: String): String = "$prefix.button"

/** The tag of the sparkle on a faction's tile. */
fun factionSparkleTag(faction: String): String = "claim.sparkle.faction.$faction"

/** The tag of the sparkle on the boons section's title line. */
const val BOONS_SPARKLE = "claim.sparkle.boons"

/** The tag of the sparkle by the title of the session in row `position`. */
fun sessionSparkleTag(position: Int): String = "claim.sparkle.session.$position"

/** The tag of the list inside the boons section and of the one on a session's page. */
const val BOONS_CLAIM = "claim.boons"
const val SESSION_CLAIM = "claim.session"
