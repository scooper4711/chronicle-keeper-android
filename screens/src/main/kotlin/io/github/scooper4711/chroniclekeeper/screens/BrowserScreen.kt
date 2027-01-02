package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.networking.RequestCount
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.refresh
import io.github.scooper4711.tabletopkit.accounts.KeptPasswordError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * One account's characters beside the selected one (`CharacterBrowser`), with its status bar, toolbar and account
 * menu. It follows whichever store the session shows, the user's own or the demo's, and every flow here changes
 * with it.
 *
 * **A browser's life.** The Apple app makes its browser afresh for each store it shows, and whenever an account
 * comes back after signing out: the selection starts empty, and a store that was never read is refreshed
 * (`refreshIfNeverRead`). Here the browser stays, and its life is the store it shows while an account is shown:
 * a new one clears the selection, but for the first, which keeps the one the app screen was made with, and a demo
 * restarted after Android ended the process, which keeps the one carried into it (`carryIntoDemo`).
 */
class BrowserScreen internal constructor(
    private val session: SessionLane,
    selected: String?,
    portraits: PortraitPlaces,
    listChoices: ChoiceStore
) {
    private val selection = MutableStateFlow(selected)

    private val ownList = CharacterListChoices(listChoices)

    /** The list's choices: the user's, kept on the device, or a demo's, kept in memory for that demo only. */
    private val shownList = MutableStateFlow(ownList)

    private val mutableSearchText = MutableStateFlow("")

    private val mutableDemoFolds = MutableStateFlow<Folds?>(null)

    /**
     * The demo's folds of the ledger and the sections, kept in memory for that demo only; null for the user's own,
     * which the app keeps in its preferences. Held here, not in a composable, so they outlive the activity being made
     * again when the window changes size (#98).
     */
    val demoFolds: StateFlow<Folds?> = mutableDemoFolds.asStateFlow()

    /**
     * The list's search, not kept, as in the Swift. The field reads it here, not from `sidebar`, which is made on the
     * lane: a field shown text that comes back later loses the keys typed meanwhile.
     */
    val searchText: StateFlow<String> = mutableSearchText.asStateFlow()

    private val mutableSidebar = MutableStateFlow(SidebarState(selected = selected))
    val sidebar: StateFlow<SidebarState> = mutableSidebar.asStateFlow()

    private val mutableDetail = MutableStateFlow<DetailState>(DetailState.Empty(BrowserText.NO_CHARACTERS))
    val detail: StateFlow<DetailState> = mutableDetail.asStateFlow()

    /** The selected character's page and what the user does on it. */
    val characterPage = CharacterPageScreen(session, selection, portraits)

    /** "Who can play...?": a search over the adventures played, opened from the toolbar. */
    val finder = AdventureFinderScreen(session, ::select)

    private val mutablePortraits = MutableStateFlow(portraits.own)

    /** Where the pictures of the account shown are kept: the demo's apart from the user's. */
    val portraits: StateFlow<PortraitStore> = mutablePortraits.asStateFlow()

    private val mutableStatus = MutableStateFlow<StatusLine>(StatusLine.Quiet)
    val status: StateFlow<StatusLine> = mutableStatus.asStateFlow()

    private val mutableToolbar = MutableStateFlow(ToolbarState())
    val toolbar: StateFlow<ToolbarState> = mutableToolbar.asStateFlow()

    private val mutableCard = MutableStateFlow(CardState())

    /** The player's ID card for the toolbar's sheet and the empty page; its PDF is null until a refresh read one. */
    val card: StateFlow<CardState> = mutableCard.asStateFlow()

    private val mutableIsDemo = MutableStateFlow(false)

    /** The demo account is shown: the status bar offers to leave it (`DemoControls`). */
    val isDemo: StateFlow<Boolean> = mutableIsDemo.asStateFlow()

    private val mutableAccountMenu = MutableStateFlow(AccountMenuItem.SignOut)
    val accountMenu: StateFlow<AccountMenuItem> = mutableAccountMenu.asStateFlow()

    init {
        session.show(mutableSidebar) { made -> made.store.followLatest(::sidebarOf) }
        session.show(mutableDetail) { made -> made.store.followLatest(::detailOf) }
        session.show(mutableStatus) { made -> made.store.followLatest { statusOf(made, it) } }
        session.show(mutableToolbar) { made -> made.store.followLatest { toolbarOf(made, it) } }
        session.show(mutableCard) { made -> made.store.followLatest(::cardOf) }
        session.show(mutablePortraits) { made -> made.mode.map(portraits::of) }
        session.show(mutableIsDemo) { made -> made.mode.map(AccountSession.Mode.Demo::equals) }
        session.show(mutableAccountMenu) { made -> made.mode.map(AccountMenuItem.Companion::of) }
        session.show(shownList) { made ->
            made.mode.map(AccountSession.Mode.Demo::equals).distinctUntilChanged().map { isDemo ->
                // Not in the Swift, which shares them: a game hidden in the demo stays shown in the user's list, and
                // what was searched in one isn't searched in the other.
                mutableSearchText.value = ""
                mutableDemoFolds.value = if (isDemo) MemoryFolds() else null
                if (isDemo) CharacterListChoices(MemoryChoiceStore()) else ownList
            }
        }
        session.act(::followLives)
    }

    /** The number of the character shown, before the lane has made its page; null for none. */
    internal val selected: String?
        get() = selection.value

    /** Shows the character with this number, or none; from any thread. */
    fun select(id: String?) {
        selection.value = id
    }

    /** The selection the demo's next life keeps instead of clearing it (`AppScreen.restoreDemo`); the lane's own. */
    private var carriedIntoDemo: String? = null

    /** Lets the demo store shown next keep `id` as its selection; called in the lane, before the demo starts. */
    internal fun carryIntoDemo(id: String?) {
        carriedIntoDemo = id
    }

    /** The list's search: names and numbers holding `text`. */
    fun search(text: String) {
        mutableSearchText.value = text
    }

    fun sortBy(sort: CharacterSort) = shownList.value.sortBy(sort)

    fun setShown(game: Campaign, isShown: Boolean) = shownList.value.setShown(game, isShown)

    fun setLowestLevel(level: Int) = shownList.value.setLowest(level)

    fun setHighestLevel(level: Int) = shownList.value.setHighest(level)

    /** Every game and level again, the menu's and the note's "Show All Characters"; the search stays. */
    fun clearFilters() = shownList.value.clear()

    /** No search and no filter: "Show All Characters" where nothing matches. */
    fun showAllCharacters() {
        mutableSearchText.value = ""
        clearFilters()
    }

    /** Reads the account again, when the session allows it (the toolbar's Refresh). */
    fun refresh() = session.act(::refreshIfAllowed)

    private fun sidebarOf(store: CharacterStore): Flow<SidebarState> =
        combine(store.roster, store.claimableRewards, selection, listView()) { roster, claimable, selected, view ->
            view.sidebar(roster, claimable, selected)
        }

    private fun listView(): Flow<ListView> =
        combine(shownList.followLatest(CharacterListChoices::choices), mutableSearchText, ::ListView)

    private fun detailOf(store: CharacterStore): Flow<DetailState> =
        combine(store.roster, selection, DetailState.Companion::of)

    /** The status bar, again whenever one of the store's flows it reads changes, or a sign-in ends. */
    private fun statusOf(made: AccountSession, store: CharacterStore): Flow<StatusLine> {
        val lines = store.refreshProgress.followLatest { progress ->
            val counts: Flow<RequestCount?> = progress?.state ?: flowOf(null)
            val boons = store.boonDownload
            combine(store.isRefreshing, store.errorMessage, boons, store.lastRefresh, counts) { _, _, _, _, _ -> }
        }
        return combine(lines, made.isSigningIn) { _, _ -> refusalOf(made, store) ?: StatusLine.of(store) }
    }

    /** What the bar says while paizo.com has refused the kept password; null when it hasn't, and during a refresh. */
    private fun refusalOf(made: AccountSession, store: CharacterStore): StatusLine? {
        if (store.isRefreshing.value || !made.isPasswordRefused) return null
        return StatusLine.PasswordRefused(store.errorMessage.value ?: FailureMessage.text(KeptPasswordError.Refused()))
    }

    private fun cardOf(store: CharacterStore): Flow<CardState> =
        combine(store.cardPDF, store.cardTitle, store.roster, CardState.Companion::of)

    private fun toolbarOf(made: AccountSession, store: CharacterStore): Flow<ToolbarState> =
        combine(made.mode, store.isRefreshing, store.cardPDF) { _, _, _ -> ToolbarState.of(made, store) }

    /**
     * Each browser's life (see the class): the store shown, or null while signed out. The store is read when the
     * mode or the store changes, not taken from what changed: the session sets the two one after the other, and the
     * pair in between (the demo's mode with the user's own store) was never shown.
     */
    private suspend fun followLives(made: AccountSession) {
        var isFirst = true
        combine(made.mode, made.store) { _, _ -> shownStore(made) }
            .distinctUntilChanged()
            .collectLatest { store ->
                if (store == null) return@collectLatest
                val carried = carriedIntoDemo.takeIf { made.isDemo }
                if (carried != null) {
                    carriedIntoDemo = null
                    selection.value = carried
                } else if (!isFirst) {
                    selection.value = null
                    finder.close()
                }
                isFirst = false
                refreshIfNeverRead(made, store)
            }
    }

    private fun shownStore(made: AccountSession): CharacterStore? =
        if (made.mode.value == AccountSession.Mode.SignedOut) null else made.store.value

    private suspend fun refreshIfNeverRead(made: AccountSession, store: CharacterStore) {
        if (store.lastRefresh.value != null || !made.canRefresh) return
        store.refresh()
    }

    private suspend fun refreshIfAllowed(made: AccountSession) {
        if (made.canRefresh) made.refreshAsAsked()
    }
}
