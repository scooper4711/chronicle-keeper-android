package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.LedgerText
import io.github.scooper4711.chroniclekeeper.screens.LegalitySign

/**
 * The sign on a purchase (`LegalityWarning`, `AccessCheck`): a warning for a purchase that may not be Society legal,
 * a green check for one the user linked to what allows it. Tapping it shows why in a popover, with the one thing to
 * do about it: link the purchase (when the app can, `onLink`), or unlink it. The Swift's hover has no touch
 * counterpart; the reasons are the sign's description for TalkBack.
 */
@Composable
fun LegalitySignView(sign: LegalitySign, tag: String, onLink: (() -> Unit)?, onUnlink: () -> Unit) {
    when (sign) {
        LegalitySign.None -> Unit
        is LegalitySign.Warning -> SignButton(
            SignFace(Icons.Default.Warning, warningInk(), "${sign.label}. ${sign.hint}"), sign.why, tag,
            action = onLink?.let { LedgerText.LINK to it }
        )
        is LegalitySign.Check -> SignButton(
            SignFace(Icons.Default.CheckCircle, CHECK_GREEN, "${sign.label}. ${sign.why}"), sign.why, tag,
            action = LedgerText.UNLINK to onUnlink
        )
    }
}

/** How a sign looks: its `icon` in its `tint`, and the `description` TalkBack reads. */
private class SignFace(val icon: ImageVector, val tint: Color, val description: String)

@Composable
private fun SignButton(face: SignFace, why: String, tag: String, action: Pair<String, () -> Unit>?) {
    var isShowing by remember { mutableStateOf(false) }
    IconButton({ isShowing = true }, Modifier.size(SIGN_BUTTON.dp).testTag(tag)) {
        Icon(face.icon, contentDescription = face.description, Modifier.size(SIGN_ICON.dp), tint = face.tint)
    }
    DropdownMenu(isShowing, { isShowing = false }) {
        Column(Modifier.widthIn(max = POPOVER_WIDTH.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(why, Modifier.semantics { contentDescription = why })
            action?.let { (title, run) ->
                TextButton({
                    isShowing = false
                    run()
                }) { Text(title) }
            }
        }
    }
}

private val CHECK_GREEN = Color(0xFF2E7D32)
private const val SIGN_BUTTON = 36
private const val SIGN_ICON = 20
private const val POPOVER_WIDTH = 300
