package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayEndpoints
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.ClaimText
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.PageBlock
import io.github.scooper4711.chroniclekeeper.screens.PageColumns
import io.github.scooper4711.chroniclekeeper.screens.PageSection
import java.io.File

/**
 * One character: level and XP, reputation, the user's own notes and settings, and every adventure played
 * (`CharacterDetailView`), a title of which opens the session's own page in its place. Where the pane is wide the
 * parts go in two columns (`PageColumns`); the pane scrolls.
 * Nothing is drawn while the store has no record for the selected number.
 */
@Composable
fun CharacterDetailView(
    screen: CharacterPageScreen,
    portraits: PortraitStore,
    modifier: Modifier = Modifier,
    confirmation: ChronicleConfirmationSlot = ChronicleSlots.App
) {
    val page by screen.page.collectAsStateWithLifecycle()
    val session by screen.sessionPage.collectAsStateWithLifecycle()
    val shown = page ?: return
    val saved = rememberSaveableStateHolder()
    val open = session
    val android = LocalContext.current
    val claim = remember(android, screen) { { openInBrowser(android, screen, OrganizedPlayEndpoints().boonsPage) } }
    CompositionLocalProvider(LocalClaimOpener provides claim) {
        if (open != null) {
            SessionDetailPane(open, screen, modifier)
        } else {
            // Keyed by the character: what the page remembers (the scroll, the folded sections) is kept while a
            // session shows, so Back returns to the page as it was.
            saved.SaveableStateProvider(shown.id) { CharacterPage(shown, screen, portraits, modifier) }
        }
        ChronicleConfirmationHost(screen.chronicle, confirmation)
        // Here, not in the ledger: it stays open when a rotation changes the panes (#118).
        SellInventoryHost(shown.id, shown.ledger, screen.ledger)
    }
}

@Composable
private fun CharacterPage(
    shown: CharacterPageState,
    screen: CharacterPageScreen,
    portraits: PortraitStore,
    modifier: Modifier
) {
    var pdfPath by rememberSaveable { mutableStateOf<String?>(null) }
    val android = LocalContext.current
    val opener = remember(android, screen) { SheetOpener(android, screen) { pdfPath = it.path } }
    val context = remember(screen, portraits, opener) { PageContext(screen, portraits, opener) }
    BoxWithConstraints(modifier) {
        val isWide = PageColumns.isWide(roomForText(maxWidth))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(SPACING)
        ) {
            for (block in shown.blocks(isWide)) Band(block, shown, context)
        }
    }
    pdfPath?.let { SheetPdf(File(it)) { pdfPath = null } }
}

@Composable
private fun Band(block: PageBlock, page: CharacterPageState, context: PageContext) {
    when (block) {
        is PageBlock.Full -> Section(block.section, page, context)
        is PageBlock.Columns -> Row(horizontalArrangement = Arrangement.spacedBy(SPACING)) {
            Stack(block.left, page, context, Modifier.weight(PageColumns.FIRST_COLUMN_WEIGHT))
            Stack(block.right, page, context, Modifier.weight(PageColumns.SECOND_COLUMN_WEIGHT))
        }
    }
}

/** One column: its parts one below another, each as tall as it needs. */
@Composable
private fun Stack(sections: List<PageSection>, page: CharacterPageState, context: PageContext, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SPACING)) {
        for (section in sections) Section(section, page, context)
    }
}

@Composable
private fun Section(section: PageSection, page: CharacterPageState, context: PageContext) {
    when (section) {
        PageSection.Header -> CharacterHeader(page, context)
        PageSection.Reputation -> page.reputation?.let { reputation ->
            ReputationGrid(reputation) { faction ->
                ClaimSparkle(ClaimText.forFaction(page.claimable, faction), factionSparkleTag(faction))
            }
        }
        PageSection.Adventures -> AdventuresTable(page, context, onOpenSession = context.screen::openSession)
        PageSection.Ledger -> WealthSection(page, context, slots = LedgerSlots.App)
        PageSection.Boons -> BoonsSection(page, context)
        PageSection.Settings -> CharacterSettingsForm(page, context)
    }
}

/** A character sheet PDF on its own, over the page, in the app's PDF viewer; Back closes it. */
@Composable
internal fun SheetPdf(file: File, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { PdfViewer(file, file.name, onBack = onClose) }
    }
}

private val SPACING = 24.dp
