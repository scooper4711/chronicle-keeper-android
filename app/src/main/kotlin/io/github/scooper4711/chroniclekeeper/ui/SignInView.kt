package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.SignInScreen
import io.github.scooper4711.chroniclekeeper.screens.SignInState
import io.github.scooper4711.tabletopkit.about.AboutDialog
import kotlinx.coroutines.Dispatchers

/**
 * Asks for the paizo.com email address and password, or offers the demo account (`SignInView`).
 *
 * The fields show `screen`'s flows and hand each change back to it; nothing here keeps what is typed, and the
 * password is in no saved state. The flows are read on `Dispatchers.Main.immediate`, so a key's change is shown in
 * the same frame it was typed in, as a text field needs.
 */
@Composable
fun SignInView(screen: SignInScreen, onDemo: () -> Unit) {
    val state by screen.state.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Header()
        Fields(screen, state)
        state.error?.let { SignInError(it) }
        Buttons(state, onSignIn = screen::submit, onDemo = onDemo)
        SignInNote(stringResource(R.string.password_note))
        AboutButton()
    }
}

private val MAXIMUM_WIDTH = 380.dp

@Composable
private fun Header() {
    Column(
        modifier = Modifier.widthIn(max = MAXIMUM_WIDTH),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Default.AccountBox, contentDescription = null, modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            stringResource(R.string.sign_in_explanation),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The two fields; the user's own password manager may fill them, as their content types say what they are. */
@Composable
private fun Fields(screen: SignInScreen, state: SignInState) {
    val email by screen.email.collectAsStateWithLifecycle(context = Dispatchers.Main.immediate)
    val password by screen.password.collectAsStateWithLifecycle(context = Dispatchers.Main.immediate)
    Column(Modifier.widthIn(max = MAXIMUM_WIDTH), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = email,
            onValueChange = screen::typeEmail,
            modifier = Modifier.fillMaxWidth()
                .semantics { contentType = ContentType.Username + ContentType.EmailAddress },
            enabled = state.areFieldsEnabled,
            label = { Text(stringResource(R.string.email_address)) },
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next,
            ),
            singleLine = true,
        )
        OutlinedTextField(
            value = password,
            onValueChange = screen::typePassword,
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
            enabled = state.areFieldsEnabled,
            label = { Text(stringResource(R.string.password)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { screen.submit() }),
            singleLine = true,
        )
    }
}

@Composable
private fun SignInError(message: String) {
    Row(
        modifier = Modifier.widthIn(max = MAXIMUM_WIDTH),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun SignInNote(note: String) {
    Text(
        note,
        modifier = Modifier.widthIn(max = MAXIMUM_WIDTH),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** About, with the privacy policy in it, for whoever is asked for a password here (#128). */
@Composable
private fun AboutButton() {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { isOpen = true }) { Text(stringResource(R.string.about)) }
    if (isOpen) AboutDialog(aboutInfo(), onDismiss = { isOpen = false })
}

@Composable
private fun Buttons(state: SignInState, onSignIn: () -> Unit, onDemo: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Button(onClick = onSignIn, enabled = state.canSignIn) {
            if (state.isSigningIn) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.sign_in))
            }
        }
        // What the sign-in waits on, when paizo.com is slow or a call is retried (#158).
        state.note?.let { SignInNote(it) }
        TextButton(onClick = onDemo, enabled = state.canTryTheDemo) { Text(stringResource(R.string.try_the_demo)) }
    }
}
