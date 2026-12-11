package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.screens.SheetConfirmationState
import io.github.scooper4711.chroniclekeeper.screens.SheetDayPicking
import io.github.scooper4711.chroniclekeeper.screens.SheetFieldState
import java.time.Instant
import java.time.LocalDate

/**
 * The confirmation's fields (`SheetFields`): the adventure with its warning, where the values come from, for a sheet
 * ahead of its report its scenario number and the day played, then the character number, XP and gold or credits,
 * each with what is wrong with it underneath.
 */
@Composable
fun SheetFieldList(state: SheetConfirmationState, actions: SheetConfirmationActions) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(state.adventure, style = MaterialTheme.typography.titleMedium)
        if (state.isReported) state.adventureWarning?.let { SheetWarningText(it) }
    }
    Quiet(state.note)
    state.unreportedNote?.let { Quiet(it) }
    for (field in state.fields) {
        SheetFieldView(state.sessionId, field) { actions.type(field.field, it) }
        if (field.field == SheetField.Code) state.day?.let { DayPlayed(state.dayTitle, it, actions.setDay) }
    }
    Text(state.fundsNote, style = MaterialTheme.typography.bodySmall, color = quiet())
}

/**
 * One field. Its text is kept here as it is typed, and each change goes to the screen: the screen's copy comes back
 * through the store's lane a beat late, which would drop characters typed quickly.
 */
@Composable
private fun SheetFieldView(sessionId: String, field: SheetFieldState, onType: (String) -> Unit) {
    var text by rememberSaveable(sessionId, field.field) { mutableStateOf(field.text) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldTitle(field.title)
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                onType(it)
            },
            modifier = Modifier.fillMaxWidth().testTag(sheetFieldTag(field.field))
                .semantics { contentDescription = field.title },
            placeholder = { Text(field.prompt) },
            singleLine = true,
            isError = field.error != null,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = TABULAR_DIGITS),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardOf(field.field), autoCorrectEnabled = false)
        )
        val error = field.error
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        } else {
            field.warning?.let { SheetWarningText(it) }
        }
    }
}

/** A scenario number can be "Quest 14", and a character number has its dash; the others are numbers. */
private fun keyboardOf(field: SheetField): KeyboardType = when (field) {
    SheetField.Xp, SheetField.Funds -> KeyboardType.Decimal
    SheetField.CharacterNumber, SheetField.Code -> KeyboardType.Text
}

/** The day played of a sheet ahead of its report: the day as text, which opens a date picker up to today. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPlayed(title: String, day: Instant, setDay: (Instant) -> Unit) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val picking = remember { SheetDayPicking { LocalDate.now() } }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldTitle(title)
        OutlinedButton({ isPicking = true }, Modifier.testTag(SHEET_DAY).semantics { contentDescription = title }) {
            Text(rememberDayFormats().abbreviated.format(day))
        }
    }
    if (!isPicking) return
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = picking.pickerMillis(day),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = picking.isSelectable(utcTimeMillis)
            override fun isSelectableYear(year: Int) = picking.isSelectableYear(year)
        }
    )
    DatePickerDialog(
        onDismissRequest = { isPicking = false },
        confirmButton = {
            TextButton({
                picker.selectedDateMillis?.let { setDay(picking.dayOf(it)) }
                isPicking = false
            }) { Text(OK) }
        },
        dismissButton = { TextButton({ isPicking = false }) { Text(CANCEL) } }
    ) { DatePicker(picker) }
}

@Composable
private fun FieldTitle(title: String) {
    Text(
        title.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = quiet()
    )
}

@Composable
private fun Quiet(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = quiet())
}

/** `sheet-field-characterNumber`, as the Swift's identifiers. */
fun sheetFieldTag(field: SheetField): String = "sheet-field-" + field.name.replaceFirstChar(Char::lowercaseChar)

const val SHEET_DAY = "sheet-field-day"

private const val OK = "OK"
private const val CANCEL = "Cancel"
