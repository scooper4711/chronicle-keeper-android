package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkIndex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The page of the selected character (`CharacterPageScreen.page`), again whenever the store's roster, files, boons or
 * rewards or the selection change; null while the store has no such record.
 */
internal fun characterPageOf(store: CharacterStore, selection: Flow<String?>): Flow<CharacterPageState?> =
    combine(
        store.roster, store.characterSheetFiles, selection, boonInputs(store), store.claimableRewards
    ) { roster, files, id, boons, rewards ->
        roster.characters.firstOrNull { it.id == id }?.let { record ->
            val claimable = rewards[record.id].orEmpty()
            val links = AccessLinkIndex(roster.characters)
            val state = BoonsState.of(roster.boons(record.id), boons, links, claimable)
            val ledger = LedgerState.ofCampaign(record, roster, links)
            CharacterPageState.of(record, PageParts(files[record.id], state, claimable, ledger))
        }
    }

/** What the store knows of the boons' PDFs, again whenever one of its flows changes. */
private fun boonInputs(store: CharacterStore): Flow<BoonInputs> =
    combine(store.boonFiles, store.unavailableBoons, store.isDownloadingBoons, store.boonDownloads) {
            files, unavailable, isDownloading, downloads ->
        BoonInputs(files, unavailable, isDownloading, hasLibrary = downloads != null)
    }
