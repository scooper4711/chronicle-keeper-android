package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState

/**
 * "Use Portrait from Demiplane" under a Demiplane link (`CharacterSettingsForm`), off while the portrait is read;
 * nothing for any other link.
 */
@Composable
fun DemiplaneButton(page: CharacterPageState, context: PageContext) {
    val demiplane = context.screen.demiplane
    val offer by demiplane.offer.collectAsStateWithLifecycle()
    val shown = offer?.takeIf { it.characterId == page.id } ?: return
    OutlinedButton({ demiplane.use(page.id) }, Modifier.testTag(USE_DEMIPLANE), enabled = !shown.isReading) {
        Text(stringResource(R.string.use_portrait_from_demiplane))
    }
}

/** The tag of the form's button. */
const val USE_DEMIPLANE = "useDemiplanePortrait"
