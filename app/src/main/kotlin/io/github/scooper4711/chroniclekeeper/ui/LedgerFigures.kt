package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.scooper4711.chroniclekeeper.screens.Figure

/**
 * A figure as the ledger shows it (`LedgerFigure`, `MoneyText`, `MoneyChangeText`): digits of one width, right
 * aligned, on one line, in the error color when it is negative (`FigureInk`).
 */
@Composable
fun LedgerFigure(figure: Figure, modifier: Modifier = Modifier) {
    Text(
        figure.text, modifier,
        color = if (figure.isNegative) MaterialTheme.colorScheme.error else Color.Unspecified,
        style = tabular(MaterialTheme.typography.bodyMedium),
        textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis
    )
}

/** The orange of a warning, for a purchase that may not be legal or a note about a boon or a sheet. */
@Composable
fun warningInk(): Color = if (isSystemInDarkTheme()) Color(0xFFFFB74D) else Color(0xFFB85C00)
