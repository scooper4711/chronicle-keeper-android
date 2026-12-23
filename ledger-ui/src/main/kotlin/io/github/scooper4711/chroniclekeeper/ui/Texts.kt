package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import io.github.scooper4711.chroniclekeeper.screens.DayFormats
import io.github.scooper4711.chroniclekeeper.screens.LargeText

// How text looks on every screen of the app: digits of one width, secondary gray, dates, and the largest sizes.

/** The font feature that gives digits one width, so numbers line up (the Swift's `monospacedDigit`). */
const val TABULAR_DIGITS = "tnum"

/** The text style with digits of one width, so numbers line up (the Swift's `monospacedDigit`). */
@Composable
fun tabular(base: TextStyle = MaterialTheme.typography.bodyMedium): TextStyle =
    base.copy(fontFeatureSettings = TABULAR_DIGITS)

/** The gray of small, secondary text (the Swift's `quiet`). */
@Composable
fun quiet(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** The formats of a day, in the user's own order. */
@Composable
fun rememberDayFormats(): DayFormats =
    remember { DayFormats(DatePatterns.abbreviatedDay(), DatePatterns.monthAndDay()) }

/** Whether the user's font is so large that parts side by side go one under the other (`LargeText`). */
@Composable
fun isLargeText(): Boolean = LargeText.stacks(LocalDensity.current.fontScale)

/** The room `width` gives text at the user's font size, in dp (`LargeText.room`). */
@Composable
fun roomForText(width: Dp): Int = LargeText.room(width.value.toInt(), LocalDensity.current.fontScale)
