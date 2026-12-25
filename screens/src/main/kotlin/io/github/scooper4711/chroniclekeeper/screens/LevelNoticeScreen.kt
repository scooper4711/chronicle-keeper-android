package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNotice
import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNoticeKeeper
import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNoticeMark
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession.Mode
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * The page that tells the player once which sessions count differently since the app knows more adventures' levels
 * (`LevelNoticeSheet`, #152). It is a page over the browser and not a sheet: a row opens its session in the browser,
 * where the choices are, and closing that session's page returns here, to the list as it is by then.
 *
 * Going to another character instead ends the notice, as "Done" does: the player went on with something else.
 * Everything here but `shown` is the lane's own.
 */
class LevelNoticeScreen internal constructor(
    private val session: SessionLane,
    private val mark: LevelNoticeMark,
    private val browser: BrowserScreen
) {
    private val mutableShown = MutableStateFlow<LevelNotice?>(null)

    /** The notice on the screen, in place of the browser; null for none. */
    val shown: StateFlow<LevelNotice?> = mutableShown.asStateFlow()

    /** The session opened from the list, while its page shows; null while none is. */
    private var visit: Visit? = null

    /** The demo that starts next shows the notice, for a test or a look at it. */
    private var isAskedInDemo = false

    init {
        session.act(::followAccount)
        session.act(::followVisit)
    }

    /** The notice is on the screen, so this device has shown it. The demo's says nothing of the user's account. */
    fun appeared() = session.act { made -> if (!made.isDemo) mark.set() }

    /** Opens a session of the list on its own page. */
    fun open(characterId: String, sessionId: String) = session.act {
        val before = browser.selected
        browser.select(characterId)
        browser.characterPage.openSession(characterId, sessionId)
        // The list stays until the page is there, so nothing else shows in between.
        browser.characterPage.sessionPage.first { it != null }
        visit = Visit(characterId, before)
        mutableShown.value = null
    }

    fun done() = session.act { mutableShown.value = null }

    /** Lets the demo started next show the notice; called in the lane, before the demo starts. */
    internal fun askInDemo() {
        isAskedInDemo = true
    }

    /** Looks whether the notice is due whenever an account is shown or was read, and takes it away with its account. */
    private suspend fun followAccount(made: AccountSession) {
        val keeper = LevelNoticeKeeper(mark, isNewInstall = made.mode.value == Mode.SignedOut)
        var account: Mode? = null
        combine(made.mode, made.store.followLatest(CharacterStore::lastRefresh)) { _, _ -> }.collect {
            if (made.mode.value != account) end()
            account = made.mode.value
            if (visit == null && mutableShown.value == null) mutableShown.value = due(made, keeper)
        }
    }

    private fun due(made: AccountSession, keeper: LevelNoticeKeeper): LevelNotice? {
        val store = made.store.value
        return when (made.mode.value) {
            Mode.SignedOut -> null
            is Mode.SignedIn -> keeper.notice(store)
            Mode.Demo -> {
                if (!isAskedInDemo || store.lastRefresh.value == null) return null
                isAskedInDemo = false
                LevelNotice.of(store)
            }
        }
    }

    private fun end() {
        visit = null
        mutableShown.value = null
    }

    /** Back to the list when the page of the session opened from it closes, with what the player chose there. */
    private suspend fun followVisit(made: AccountSession) {
        browser.characterPage.sessionPage.collect { page -> if (page == null) visit?.let { returnFrom(it, made) } }
    }

    private fun returnFrom(ended: Visit, made: AccountSession) {
        visit = null
        if (browser.selected != ended.characterId) return
        mutableShown.value = LevelNotice.of(made.store.value)
        // Under the list, the browser is where it was before.
        browser.select(ended.selectedBefore)
    }

    private data class Visit(val characterId: String, val selectedBefore: String?)
}
