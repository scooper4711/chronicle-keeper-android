package io.github.scooper4711.chroniclekeeper.ui

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.BrowserScreen
import io.github.scooper4711.chroniclekeeper.screens.PasswordScreen
import io.github.scooper4711.chroniclekeeper.screens.StatusLine
import io.github.scooper4711.chroniclekeeper.signin.RefusedPasswordLine
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * The last read of paizo.com, a read in progress or what went wrong, and in the demo a way out of it (`StatusBar`).
 * It sits above the gesture bar, clear of the system's bars.
 */
@Composable
fun StatusBar(browser: BrowserScreen, password: PasswordScreen, onLeaveDemo: () -> Unit) {
    val status by browser.status.collectAsStateWithLifecycle()
    val isDemo by browser.isDemo.collectAsStateWithLifecycle()
    Surface(tonalElevation = 3.dp) {
        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.labelMedium) {
            // The demo's controls go on a line of their own where both don't fit, so neither is cut short.
            FlowRow(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(BAR_SIDES))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                StatusText(status, password)
                if (isDemo) DemoControls(onLeaveDemo)
            }
        }
    }
}

/** The bar sits clear of the gesture bar and of a cutout at either side. */
private val BAR_SIDES = WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom

/** The bar's account of reading paizo.com (`StatusText`). */
@Composable
private fun StatusText(status: StatusLine, password: PasswordScreen) {
    Row(
        // Room before the demo's controls.
        modifier = Modifier.padding(end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (status) {
            is StatusLine.Reading -> Reading(status.fraction, status.note)
            is StatusLine.Failed -> Failed(status.message)
            is StatusLine.PasswordRefused -> RefusedPasswordLine(status.message, password)
            is StatusLine.DownloadingBoons -> DownloadingBoons(status)
            is StatusLine.Read -> Read(status.at)
            StatusLine.Quiet -> Unit
        }
    }
}

/** A bar that fills as paizo.com answers, or a spinner before the first request is known (`RefreshProgressView`). */
@Composable
private fun Reading(fraction: Double?, note: String?) {
    val label = stringResource(R.string.reading_paizo_progress)
    val indicator = Modifier.size(16.dp).semantics { contentDescription = label }
    if (fraction != null) {
        CircularProgressIndicator(progress = { fraction.toFloat() }, modifier = indicator, strokeWidth = 2.dp)
    } else {
        CircularProgressIndicator(modifier = indicator, strokeWidth = 2.dp)
    }
    // What the calls wait on, when they do, so a slow paizo.com doesn't look like a hung app.
    Text(note ?: stringResource(R.string.reading_paizo), maxLines = 1)
}

/** What went wrong, never cut short: a site-change message ends with where to find an update. */
@Composable
private fun Failed(message: String) {
    Icon(
        Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.error,
    )
    Text(message)
}

@Composable
private fun DownloadingBoons(status: StatusLine.DownloadingBoons) {
    val label = stringResource(R.string.downloading_boons_progress)
    LinearProgressIndicator(
        progress = { status.fraction.toFloat() },
        modifier = Modifier.width(120.dp).semantics { contentDescription = label },
    )
    Text(status.note ?: stringResource(R.string.downloading_boons, status.done, status.total), maxLines = 1)
}

/** "Read 5 minutes ago", said again each minute. */
@Composable
private fun Read(at: Instant) {
    val now by produceState(System.currentTimeMillis()) {
        while (isActive) {
            delay(DateUtils.MINUTE_IN_MILLIS)
            value = System.currentTimeMillis()
        }
    }
    Text(stringResource(R.string.read_at, ago(at.toEpochMilli(), now)), maxLines = 1)
}

/** "now" within the minute, as the Swift's named relative date says, else "5 minutes ago" and the like. */
private fun ago(at: Long, now: Long): String =
    if (now - at < DateUtils.MINUTE_IN_MILLIS) {
        RelativeDateTimeFormatter.getInstance().format(Direction.PLAIN, AbsoluteUnit.NOW)
    } else {
        DateUtils.getRelativeTimeSpanString(at, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }

/** Leaving the demo, with a label that says it is the demo (`DemoControls`). */
@Composable
private fun DemoControls(onLeaveDemo: () -> Unit) {
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.demo_account), color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onLeaveDemo) { Text(stringResource(R.string.leave_the_demo)) }
    }
}
