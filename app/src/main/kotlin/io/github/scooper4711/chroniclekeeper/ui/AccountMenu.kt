package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.AccountMenuItem
import io.github.scooper4711.chroniclekeeper.screens.AppScreen
import io.github.scooper4711.tabletopkit.about.AboutDialog
import io.github.scooper4711.tabletopkit.about.AboutInfo

/** The Account menu (`AccountMenu`): About, and signing out, or leaving the demo in the demo. The style comes later. */
@Composable
fun AccountMenu(appScreen: AppScreen) {
    val item by appScreen.browser.accountMenu.collectAsStateWithLifecycle()
    var isOpen by remember { mutableStateOf(false) }
    var isAboutOpen by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(Icons.Default.AccountCircle, contentDescription = stringResource(R.string.account))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.about)) },
                onClick = {
                    isOpen = false
                    isAboutOpen = true
                },
            )
            val (label, action) = when (item) {
                AccountMenuItem.SignOut -> R.string.sign_out to appScreen::signOut
                AccountMenuItem.LeaveDemo -> R.string.leave_the_demo to appScreen::leaveDemo
            }
            DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    isOpen = false
                    action()
                },
                modifier = Modifier.testTag(ACCOUNT_MENU_ITEM),
            )
        }
    }
    if (isAboutOpen) AboutDialog(aboutInfo(), onDismiss = { isAboutOpen = false })
}

/** About, with the privacy policy in it, for whoever is asked for a password here (#128). */
@Composable
internal fun AboutButton() {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { isOpen = true }) { Text(stringResource(R.string.about)) }
    if (isOpen) AboutDialog(aboutInfo(), onDismiss = { isOpen = false })
}

/** What About says of this app; the sign-in screen opens it too. */
@Composable
internal fun aboutInfo() = AboutInfo(
    appName = stringResource(R.string.app_name),
    tagline = stringResource(R.string.about_tagline),
    credits = stringArrayResource(R.array.about_credits).toList(),
    contactUrl = stringResource(R.string.url_contact),
    privacyUrl = stringResource(R.string.url_privacy),
    tipUrl = stringResource(R.string.url_tip),
    licensesFolder = "items/Licenses"
)

/** The tag of the menu's last item, which the tests find: "Leave the Demo" is in the status bar too. */
const val ACCOUNT_MENU_ITEM = "accountMenuItem"
