package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.ChronicleSheetState
import io.github.scooper4711.chroniclekeeper.screens.SessionDetailState
import java.io.File

/**
 * A session's chronicle sheet under its details (`ChronicleSheetSection`), as a message shows its attachment: what
 * was kept from it and its warnings, the pages themselves, and a menu to open, share, check or remove the sheet, or to
 * attach one. The confirmation it leads to is drawn over the whole page (`ChronicleConfirmationHost`).
 */
@Composable
fun ChronicleSheetSection(detail: SessionDetailState, screen: CharacterPageScreen) {
    val sheet = detail.chronicle ?: return
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().testTag(CHRONICLE_SECTION), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                ChronicleSheetState.TITLE, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            ChronicleMenu(sheet, screen) { viewing = it.path }
        }
        SheetReadingSummary(sheet, screen)
        val file = sheet.file
        if (file != null) {
            ChroniclePageStack(file, onOpen = { viewing = file.path })
        } else {
            sheet.invitation?.let { Text(it, color = quiet()) }
        }
    }
    viewing?.let { SheetPdf(File(it)) { viewing = null } }
}

/** What was kept from the sheet, with the way to correct it, and each warning with what the user can do about it. */
@Composable
private fun SheetReadingSummary(sheet: ChronicleSheetState, screen: CharacterPageScreen) {
    val chronicle = screen.chronicle
    sheet.summary?.let { summary ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(summary, Modifier.weight(1f).testTag(SHEET_READING_SUMMARY))
            TextButton(
                onClick = { chronicle.check(sheet.characterId, sheet.sessionId) }, Modifier.testTag(SHEET_READING_EDIT)
            ) { Text(ChronicleSheetState.EDIT) }
        }
    }
    for (warning in sheet.warnings) {
        SheetWarningRow(
            warning,
            onUseSheetAmount = { chronicle.useSheetAmount(sheet.characterId, sheet.sessionId) },
            onClear = { chronicle.clearWarning(sheet.characterId, sheet.sessionId, warning.id) }
        )
    }
    sheet.elsewhere?.let {
        SheetElsewhereRow(
            it,
            onMove = { chronicle.move(sheet.characterId, sheet.sessionId) },
            onKeepWaiting = { chronicle.keepWaiting(sheet.characterId, sheet.sessionId) }
        )
    }
}

const val CHRONICLE_SECTION = "chronicle-sheet-section"
const val SHEET_READING_SUMMARY = "sheet-reading-summary"
const val SHEET_READING_EDIT = "sheet-reading-edit"
