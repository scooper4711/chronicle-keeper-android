package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import io.github.scooper4711.chroniclekeeper.screens.DayFormats

// How text looks on every screen of the app: digits of one width, secondary gray, and dates.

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
