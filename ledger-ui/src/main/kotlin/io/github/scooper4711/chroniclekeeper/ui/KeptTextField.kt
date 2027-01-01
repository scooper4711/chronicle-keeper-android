package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.scooper4711.chroniclekeeper.screens.TypedOutcome

/** What a field holds and how it reads what was typed. */
class KeptEntry<V>(
    /** The value the field was given: another one puts its text in place of what was typed. */
    val key: Any?,
    /** The field's text for that value. */
    val shown: String,
    val commit: (typed: String) -> TypedOutcome<V>
)

/** How such a field looks: what it shows while empty, its keyboard and which side its text is on. */
class KeptFieldLook(val placeholder: String, val keyboard: KeyboardType, val align: TextAlign)

/**
 * A field of one line that saves by itself: on Done, when it loses focus, and when it leaves the screen with a change
 * typed (a page closed or another character chosen), which the Swift's fields do by losing focus. A new value is kept
 * too when the app goes to the background, since an app swiped away there gets no chance to (#160). Text that doesn't
 * read as a value is put back as it was.
 */
@Composable
fun <V> KeptTextField(
    entry: KeptEntry<V>,
    look: KeptFieldLook,
    modifier: Modifier,
    onOutcome: (TypedOutcome<V>) -> Unit
) {
    val text = rememberSaveable(entry.key) { mutableStateOf(entry.shown) }
    val focus = LocalFocusManager.current
    var hadFocus by remember { mutableStateOf(false) }
    val commit by rememberUpdatedState { save(text, entry, onOutcome) }
    DisposableEffect(text) { onDispose { commit() } }
    // Only a new value: the player may have emptied the field, or typed half, to look the number up in another app.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (entry.commit(text.value) is TypedOutcome.Saved) commit()
    }
    OutlinedTextField(
        value = text.value,
        onValueChange = { text.value = it },
        modifier = modifier.onFocusChanged { state ->
            if (hadFocus && !state.isFocused) commit()
            hadFocus = state.isFocused
        },
        placeholder = { Text(look.placeholder) },
        singleLine = true,
        textStyle = tabular().copy(textAlign = look.align),
        keyboardOptions = KeyboardOptions(keyboardType = look.keyboard, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() })
    )
}

/** What leaving the field does with the text typed; the one who shows the field hears of it, but not of no change. */
private fun <V> save(text: MutableState<String>, entry: KeptEntry<V>, onOutcome: (TypedOutcome<V>) -> Unit) {
    val outcome = entry.commit(text.value)
    when (outcome) {
        TypedOutcome.Unchanged -> return
        TypedOutcome.Cleared -> Unit
        is TypedOutcome.Saved -> text.value = outcome.text
        is TypedOutcome.Refused -> text.value = outcome.text
    }
    onOutcome(outcome)
}
