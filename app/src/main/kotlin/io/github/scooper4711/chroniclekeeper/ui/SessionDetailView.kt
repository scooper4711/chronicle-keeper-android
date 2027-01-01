package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.GameMasterState
import io.github.scooper4711.chroniclekeeper.screens.SessionDetailState
import io.github.scooper4711.chroniclekeeper.screens.SessionPageState

/**
 * One session on the detail pane's own page (`SessionDetailView`), in place of the character's: laid out like a
 * message, with the adventure as its subject, the Game Master as its sender and everything the table's row
 * abbreviates spelled out as its text, and the chronicle sheet below it as its attachment. Back returns to the
 * character (the browser's top bar and the system's Back).
 */
@Composable
fun SessionDetailPane(page: SessionPageState, screen: CharacterPageScreen, modifier: Modifier = Modifier) {
    when (page) {
        is SessionPageState.Details -> SessionDetailView(page.session, screen, modifier)
        // The page closes itself and is never handed to the view; nothing is drawn if it were.
        SessionPageState.Closed -> Unit
        SessionPageState.NotFound -> SessionNotFound(modifier)
    }
}

/** A scrolling column at most 700 dp wide, left-aligned, so that a tablet's long lines stay readable. */
@Composable
private fun SessionDetailView(detail: SessionDetailState, screen: CharacterPageScreen, modifier: Modifier) {
    val actions = RowActions(openSession = {}) { row, track ->
        screen.setTrackOverride(row.characterId, row.sessionId, track)
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag(SESSION_DETAIL)) {
        Column(
            Modifier.widthIn(max = PAGE_WIDTH).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            detail.unreportedBanner?.let { UnreportedBanner(it) }
            detail.duplicate?.let {
                DuplicateBanner(
                    it,
                    onUseReplay = { screen.useReplay(detail.characterId, detail.sessionId) },
                    onRemoveReplay = { screen.removeReplay(detail.characterId, detail.sessionId) }
                )
            }
            SessionHeader(detail)
            HorizontalDivider()
            SessionFacts(detail, factActions(detail, screen, actions))
            HorizontalDivider()
            ChronicleSheetSection(detail, screen)
        }
    }
}

/** What the facts change: the track, who played the session, when its credit applies and its Chronicle's number. */
private fun factActions(detail: SessionDetailState, screen: CharacterPageScreen, row: RowActions) = FactActions(
    row,
    choosePregen = { level -> screen.setPregenLevel(detail.characterId, detail.sessionId, level) },
    chooseTiming = { timing -> screen.setCreditTiming(detail.characterId, detail.sessionId, timing) },
    typeNumber = { number -> screen.setChronicleNumber(detail.characterId, detail.sessionId, number) }
)

/**
 * The top of the message: the adventure, who ran it and for which character, and when (`SessionHeader`). Covers
 * aren't started on Android yet, so there is no cover beside the title.
 */
@Composable
private fun SessionHeader(detail: SessionDetailState) {
    val header = detail.header
    Column(Modifier.testTag(SESSION_HEADER), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            header.title, Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            header.gameMaster?.let { InitialsBadge(it.initials) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                header.gameMaster?.let { Sender(it) }
                Text(header.recipient, color = quiet())
            }
            DateCell(SESSION_POSITION, detail.row, rememberDayFormats(), Modifier)
        }
    }
}

/** Who ran the session, and what the credit is. */
@Composable
private fun Sender(gameMaster: GameMasterState) {
    Text(gameMaster.name, style = MaterialTheme.typography.titleSmall)
    Text(gameMaster.credit, color = quiet())
}

/** A sender's initials in a circle, as a mail app shows someone without a picture. */
@Composable
private fun InitialsBadge(initials: String) {
    Box(
        Modifier.size(BADGE_SIDE).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall
        )
    }
}

/** `ContentUnavailableView`: the session isn't there any more. */
@Composable
private fun SessionNotFound(modifier: Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.testTag(SESSION_NOT_FOUND),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Email, contentDescription = null, Modifier.size(40.dp), tint = quiet())
            Text(SessionPageState.NotFound.TITLE, style = MaterialTheme.typography.titleLarge)
            Text(
                SessionPageState.NotFound.DESCRIPTION, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium, color = quiet()
            )
        }
    }
}

/** The tags of the page, as the tests find them. */
const val SESSION_DETAIL = "session-detail"
const val SESSION_HEADER = "session-header"
const val SESSION_NOT_FOUND = "session-not-found"

private val PAGE_WIDTH = 700.dp
private val BADGE_SIDE = 40.dp
