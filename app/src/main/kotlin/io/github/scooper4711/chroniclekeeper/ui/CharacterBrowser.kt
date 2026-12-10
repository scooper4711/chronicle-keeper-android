package io.github.scooper4711.chroniclekeeper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.AppScreen
import io.github.scooper4711.chroniclekeeper.screens.BrowserLayout
import io.github.scooper4711.chroniclekeeper.screens.BrowserScreen
import io.github.scooper4711.chroniclekeeper.screens.DetailState

/**
 * One account's characters beside the selected one (`CharacterBrowser`), with the toolbar above and the status bar
 * below. Where the window is narrow the detail shows over the list, and Back returns to the list.
 */
@Composable
fun CharacterBrowser(appScreen: AppScreen, portraits: PortraitStore) {
    val browser = appScreen.browser
    KeptSelection(browser)
    val detail by browser.detail.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = BrowserLayout.of(maxWidth.value.toInt(), detail)
        val showList = { browser.select(null) }
        BackHandler(enabled = layout == BrowserLayout.Detail, onBack = showList)
        Scaffold(
            topBar = { BrowserTopBar(appScreen, onBack = showList.takeIf { layout == BrowserLayout.Detail }) },
            bottomBar = { StatusBar(browser, onLeaveDemo = appScreen::leaveDemo) },
        ) { padding ->
            val content = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
            when (layout) {
                BrowserLayout.SideBySide -> Row(content) {
                    CharacterSidebar(browser, portraits, Modifier.width(SIDEBAR_WIDTH).fillMaxHeight())
                    VerticalDivider()
                    CharacterDetail(browser, Modifier.weight(1f).fillMaxHeight())
                }
                BrowserLayout.List -> CharacterSidebar(browser, portraits, content)
                BrowserLayout.Detail -> CharacterDetail(browser, content)
            }
        }
    }
}

private val SIDEBAR_WIDTH = 300.dp

/**
 * Keeps the selected character's number across the end of the process, as an id is no secret: the browser is told
 * it again when it is first shown, then the kept one follows the browser's.
 */
@Composable
private fun KeptSelection(browser: BrowserScreen) {
    var kept by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(browser) {
        kept?.let(browser::select)
        browser.sidebar.collect { kept = it.selected }
    }
}

/** "Characters", Back over a character on a phone, and the toolbar's buttons: Refresh and the account menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserTopBar(appScreen: AppScreen, onBack: (() -> Unit)?) {
    val toolbar by appScreen.browser.toolbar.collectAsStateWithLifecycle()
    TopAppBar(
        title = { Text(stringResource(R.string.characters)) },
        navigationIcon = {
            onBack?.let {
                IconButton(onClick = it) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
        },
        actions = {
            IconButton(onClick = appScreen.browser::refresh, enabled = toolbar.canRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh))
            }
            AccountMenu(appScreen)
        },
    )
}

/** The selected character, or why there is none (`EmptyPage`). Until the character's page is drawn, its heading. */
@Composable
private fun CharacterDetail(browser: BrowserScreen, modifier: Modifier) {
    val detail by browser.detail.collectAsStateWithLifecycle()
    val sidebar by browser.sidebar.collectAsStateWithLifecycle()
    Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        when (val shown = detail) {
            is DetailState.Empty -> EmptyPage(shown.message)
            is DetailState.Character -> sidebar.row(shown.id)?.let { row ->
                // One heading for the screen reader: the name and the level line.
                val titleBlock = Modifier.fillMaxSize().testTag(CHARACTER_HEADING)
                    .semantics(mergeDescendants = true) { heading() }
                Column(titleBlock) {
                    Text(row.name, style = MaterialTheme.typography.headlineMedium)
                    Text(row.levelText, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun EmptyPage(message: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.no_character_selected), style = MaterialTheme.typography.titleLarge)
        Text(
            message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The tag of the selected character's heading, which the tests find. */
const val CHARACTER_HEADING = "characterHeading"
