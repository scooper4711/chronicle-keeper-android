package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.AccountMenuItem
import io.github.scooper4711.chroniclekeeper.screens.AppScreen

/** The Account menu (`AccountMenu`): signing out, or leaving the demo in the demo. About and the style come later. */
@Composable
fun AccountMenu(appScreen: AppScreen) {
    val item by appScreen.browser.accountMenu.collectAsStateWithLifecycle()
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(Icons.Default.AccountCircle, contentDescription = stringResource(R.string.account))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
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
}

/** The tag of the menu's one item, which the tests find: "Leave the Demo" is in the status bar too. */
const val ACCOUNT_MENU_ITEM = "accountMenuItem"
