package io.github.scooper4711.chroniclekeeper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.levelnotice.CharacterChange
import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNotice
import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNoticeText
import io.github.scooper4711.chroniclekeeper.levelnotice.SessionChange
import io.github.scooper4711.chroniclekeeper.screens.LevelNoticeScreen

/** The notice about new levels while there is one to show, else the browser. */
@Composable
fun LevelNoticeHost(screen: LevelNoticeScreen, browser: @Composable () -> Unit) {
    val notice by screen.shown.collectAsStateWithLifecycle()
    // Here, not on the page: the list is where it was when a session's page closes.
    val list = rememberLazyListState()
    val shown = notice
    if (shown == null) {
        browser()
    } else {
        BackHandler(onBack = screen::done)
        LevelNoticePage(shown, onOpen = screen::open, onDone = screen::done, list = list)
        LaunchedEffect(screen) { screen.appeared() }
    }
}

/**
 * Which sessions count differently, by character, and what the player can do (`LevelNoticeSheet`). The title scrolls
 * with the text and "Done" stays below it, so both have room at the largest text.
 */
@Composable
fun LevelNoticePage(
    notice: LevelNotice,
    onOpen: (characterId: String, sessionId: String) -> Unit,
    onDone: () -> Unit,
    list: LazyListState = rememberLazyListState()
) {
    Scaffold(bottomBar = { DoneBar(onDone) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = PAGE_WIDTH).fillMaxSize().testTag(LEVEL_NOTICE),
                state = list,
                contentPadding = PaddingValues(vertical = 24.dp)
            ) {
                item { Introduction(notice) }
                for (character in notice.characters) changes(character, onOpen)
                items(LevelNoticeText.advice(notice)) {
                    Text(it, Modifier.padding(EDGE, 16.dp, EDGE, 0.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun Introduction(notice: LevelNotice) {
    Column(Modifier.padding(horizontal = EDGE), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            LevelNoticeText.title(notice), Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        Text(LevelNoticeText.introduction(notice), style = MaterialTheme.typography.bodyLarge)
    }
}

private fun LazyListScope.changes(character: CharacterChange, onOpen: (String, String) -> Unit) {
    item(key = character.id) { CharacterHeading(character) }
    items(character.sessions, key = { "${character.id} ${it.id}" }) { session ->
        SessionRow(session) { onOpen(character.id, session.id) }
        HorizontalDivider(Modifier.padding(horizontal = EDGE))
    }
}

@Composable
private fun CharacterHeading(character: CharacterChange) {
    Column(Modifier.padding(EDGE, 24.dp, EDGE, 4.dp).semantics(mergeDescendants = true) { heading() }) {
        Text(character.name, style = MaterialTheme.typography.titleMedium)
        character.total?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = quiet()) }
    }
}

/** A session, which opens its page: the arrow says so, as nothing else in the row looks like a button. */
@Composable
private fun SessionRow(session: SessionChange, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).heightIn(min = 56.dp)
            .padding(horizontal = EDGE, vertical = 12.dp).testTag(levelNoticeRowTag(session.id)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(session.title, style = MaterialTheme.typography.bodyLarge)
            Text(LevelNoticeText.explanation(session), style = MaterialTheme.typography.bodyMedium, color = quiet())
        }
        // The row is a button already, so the arrow needs no words.
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = quiet())
    }
}

@Composable
private fun DoneBar(onDone: () -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(EDGE, 12.dp), Alignment.Center) {
        // As wide as the text above it.
        val width = Modifier.widthIn(max = PAGE_WIDTH - EDGE * 2).fillMaxWidth()
        Button(onClick = onDone, width.testTag(LEVEL_NOTICE_DONE)) { Text(LevelNoticeText.DONE) }
    }
}

const val LEVEL_NOTICE = "level-notice"
const val LEVEL_NOTICE_DONE = "level-notice-done"

/** The tag of a session's row, which the tests find. */
fun levelNoticeRowTag(sessionId: String) = "level-notice-$sessionId"

private val PAGE_WIDTH = 700.dp
private val EDGE = 24.dp
