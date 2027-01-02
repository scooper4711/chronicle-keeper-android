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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.AppScreen
import io.github.scooper4711.chroniclekeeper.screens.BackAction
import io.github.scooper4711.chroniclekeeper.screens.BrowserLayout
import io.github.scooper4711.chroniclekeeper.screens.BrowserScreen
import io.github.scooper4711.chroniclekeeper.screens.CardState
import io.github.scooper4711.chroniclekeeper.screens.DetailState
import io.github.scooper4711.chroniclekeeper.screens.SessionPageState

/**
 * One account's characters beside the selected one (`CharacterBrowser`), with the toolbar above and the status bar
 * below. Where the window is narrow the detail shows over the list, and Back returns to the list; over a session's
 * page, Back returns to the character's.
 */
@Composable
fun CharacterBrowser(appScreen: AppScreen) {
    // The demo's folds are kept in memory, a fresh set for each demo; the user's own in their preferences.
    val demoFolds by appScreen.browser.demoFolds.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalFolds provides demoFolds) {
        LevelNoticeHost(appScreen.levelNotice) { BrowserBody(appScreen) }
    }
}

@Composable
private fun BrowserBody(appScreen: AppScreen) {
    val browser = appScreen.browser
    val portraits by browser.portraits.collectAsStateWithLifecycle()
    var showsCard by rememberSaveable { mutableStateOf(false) }
    CardSheet(browser, showsCard) { showsCard = false }
    AdventureFinderDialog(browser.finder, portraits)
    val detail by browser.detail.collectAsStateWithLifecycle()
    val isSessionOpen = browser.characterPage.sessionPage.collectAsStateWithLifecycle().value != null
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = BrowserLayout.of(maxWidth.value.toInt(), detail)
        val back = layout.back(isSessionOpen = isSessionOpen)
        val goBack = { goBack(back, browser) }
        BackHandler(enabled = back != BackAction.None, onBack = goBack)
        Scaffold(
            topBar = {
                BrowserTopBar(
                    appScreen,
                    onBack = goBack.takeIf { back != BackAction.None },
                    onShowCard = { showsCard = true },
                    title = topBarTitle(layout, browser)
                )
            },
            bottomBar = { StatusBar(browser, appScreen.password, onLeaveDemo = appScreen::leaveDemo) },
        ) { padding ->
            // The keyboard's room too: edge to edge, the window doesn't shrink for it, and the ledger's editor
            // sits low.
            val content = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
            val listWidth = BrowserLayout.listWidth(maxWidth.value.toInt(), LocalDensity.current.fontScale).dp
            BrowserPanes(BrowserFrame(layout, listWidth), browser, portraits, content)
        }
    }
}

/** How the browser is laid out, and how wide its list is beside the detail. */
private class BrowserFrame(val layout: BrowserLayout, val listWidth: Dp)

@Composable
private fun BrowserPanes(frame: BrowserFrame, browser: BrowserScreen, portraits: PortraitStore, modifier: Modifier) {
    when (frame.layout) {
        BrowserLayout.SideBySide -> Row(modifier) {
            CharacterSidebar(browser, portraits, Modifier.width(frame.listWidth).fillMaxHeight())
            VerticalDivider()
            CharacterDetail(browser, portraits, Modifier.weight(1f).fillMaxHeight())
        }
        BrowserLayout.List -> CharacterSidebar(browser, portraits, modifier)
        BrowserLayout.Detail -> CharacterDetail(browser, portraits, modifier)
    }
}

/** The ID card on its own, over the browser, while `isShown` and a refresh has read a card (`showsCard`). */
@Composable
private fun CardSheet(browser: BrowserScreen, isShown: Boolean, onDismiss: () -> Unit) {
    val card by browser.card.collectAsStateWithLifecycle()
    val pdf = card.pdf
    if (isShown && pdf != null) OrganizedPlayCardSheet(pdf, card.sheetTitle, card.playerNumber, onDismiss)
}

/**
 * "Characters", Back over a character on a phone, and the toolbar's buttons: "Who can play...?", the ID card,
 * Refresh and the account menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserTopBar(appScreen: AppScreen, onBack: (() -> Unit)?, onShowCard: () -> Unit, title: String) {
    val toolbar by appScreen.browser.toolbar.collectAsStateWithLifecycle()
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            onBack?.let {
                IconButton(onClick = it) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
        },
        actions = {
            IconButton(onClick = appScreen.browser.finder::open, Modifier.testTag(OPEN_FINDER)) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.who_can_play))
            }
            IconButton(onClick = onShowCard, enabled = toolbar.hasCard) {
                Icon(Icons.Default.AccountBox, contentDescription = stringResource(R.string.show_organized_play_id))
            }
            IconButton(onClick = appScreen.browser::refresh, enabled = toolbar.canRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh))
            }
            AccountMenu(appScreen)
        },
    )
}

/** Back closes the session's page first; over a character on a phone it returns to the list. */
private fun goBack(back: BackAction, browser: BrowserScreen) = when (back) {
    BackAction.CloseSession -> browser.characterPage.closeSession()
    BackAction.ShowList -> browser.select(null)
    BackAction.None -> Unit
}

/**
 * The open session's adventure, else the character's name where the detail covers the list, else "Characters" (the
 * Swift's navigation title).
 */
@Composable
private fun topBarTitle(layout: BrowserLayout, browser: BrowserScreen): String {
    val page by browser.characterPage.page.collectAsStateWithLifecycle()
    val session by browser.characterPage.sessionPage.collectAsStateWithLifecycle()
    val sessionTitle = (session as? SessionPageState.Details)?.session?.title
    return layout.title(page?.name, sessionTitle) ?: stringResource(R.string.characters)
}

/** The selected character's page, or why there is none (`EmptyPage`). */
@Composable
private fun CharacterDetail(browser: BrowserScreen, portraits: PortraitStore, modifier: Modifier) {
    val detail by browser.detail.collectAsStateWithLifecycle()
    val card by browser.card.collectAsStateWithLifecycle()
    when (val shown = detail) {
        is DetailState.Empty -> Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            EmptyPage(shown.message, card)
        }
        is DetailState.Character -> CharacterDetailView(browser.characterPage, portraits, modifier)
    }
}

/** What the page says with no character selected, below the player's ID card once a refresh has read it. */
@Composable
private fun EmptyPage(message: String, card: CardState) {
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        card.pdf?.let {
            OrganizedPlayCardView(it, card.playerNumber, Modifier.widthIn(max = 420.dp).padding(bottom = 12.dp))
        }
        Text(stringResource(R.string.no_character_selected), style = MaterialTheme.typography.titleLarge)
        Text(
            message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The tag of the toolbar's "Who can play...?" button, which the tests find. */
const val OPEN_FINDER = "openFinder"

/** The tag of the selected character's heading, which the tests find. */
const val CHARACTER_HEADING = "characterHeading"
