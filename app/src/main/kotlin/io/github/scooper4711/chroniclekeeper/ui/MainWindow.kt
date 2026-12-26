package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.AccountState
import io.github.scooper4711.chroniclekeeper.screens.AppScreen
import io.github.scooper4711.chroniclekeeper.signin.SignInView

/**
 * The app's screen (`MainWindow`): a wait while the session is made, why it couldn't be, the sign-in screen until
 * there is an account to show, then the account's characters.
 */
@Composable
fun ChronicleKeeperScreen(appScreen: AppScreen) {
    val account by appScreen.account.collectAsStateWithLifecycle()
    when (val shown = account) {
        AccountState.Loading -> Centered { CircularProgressIndicator() }
        is AccountState.Unavailable -> Centered { Text(shown.message, textAlign = TextAlign.Center) }
        AccountState.SignedOut -> SignInView(
            appScreen.signIn, stringResource(R.string.app_name), onDemo = appScreen::startDemo,
            about = { AboutButton() },
        )
        is AccountState.SignedIn, AccountState.Demo -> CharacterBrowser(appScreen)
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp), contentAlignment = Alignment.Center) {
        content()
    }
}
