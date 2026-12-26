package io.github.scooper4711.chroniclekeeper.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.screens.PasswordScreen
import kotlinx.coroutines.Dispatchers

/**
 * The status bar's line after paizo.com refused the kept password: why, and the button that asks for a new one. The
 * dialog belongs to the line, so it goes with it once paizo.com has accepted a password.
 */
@Composable
fun RefusedPasswordLine(message: String, screen: PasswordScreen) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    // The button goes on a line of its own where both don't fit, so neither is cut short.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.error,
            )
            Text(message)
        }
        TextButton(
            onClick = {
                // It opens empty, also when the line went away the last time without the dialog being closed.
                screen.close()
                isAsking = true
            },
        ) { Text(stringResource(R.string.update_password_item)) }
    }
    if (!isAsking) return
    UpdatePasswordDialog(
        screen,
        onClose = {
            isAsking = false
            screen.close()
        },
    )
}

/** Asks for the new password of the account shown (`PasswordScreen`). Closing it cancels a check under way. */
@Composable
private fun UpdatePasswordDialog(screen: PasswordScreen, onClose: () -> Unit) {
    val state by screen.state.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.update_password)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                UpdatePasswordFields(screen)
            }
        },
        confirmButton = {
            TextButton(onClick = screen::submit, enabled = state.canSignIn) { Text(stringResource(R.string.sign_in)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
        // A tap beside it would drop what was typed.
        properties = DialogProperties(dismissOnClickOutside = false),
    )
}

@Composable
private fun UpdatePasswordFields(screen: PasswordScreen) {
    val state by screen.state.collectAsStateWithLifecycle()
    val email by screen.email.collectAsStateWithLifecycle()
    val password by screen.password.collectAsStateWithLifecycle(context = Dispatchers.Main.immediate)
    Text(email)
    PasswordField(password, screen::typePassword, onDone = screen::submit, isEnabled = state.areFieldsEnabled)
    state.error?.let { SignInError(it) }
    // What the check waits on, or that it is under way: the button only goes gray.
    if (state.isSigningIn) SignInNote(state.note ?: stringResource(R.string.checking_password))
    SignInNote(stringResource(R.string.password_note))
}
