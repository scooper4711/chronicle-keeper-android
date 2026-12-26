package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.levelnotice.DemoLevelNotice
import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNoticeKeeper
import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNoticeMark
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * The one model the app holds for its whole run: which account it shows, the sign-in screen and the browser, and
 * what starts with the app (`ChronicleKeeperApp`, `MainWindow`).
 *
 * `lane` is the store's lane (see `CharacterStore`): a scope whose dispatcher runs one thing at a time and isn't the
 * main thread. The session is made there with `makeSession`, and every action runs there on it. The flows here and
 * in the screens may be read from any thread; the actions may be called from any thread.
 *
 * `portraits` is where the characters' pictures are kept, the user's and the demo's. `selected` is the character the
 * browser shows first, such as the one shown before Android ended the process. `listChoices` keeps the character
 * list's sort and filters: the device's preferences in the app. `levelNoticeMark` remembers that the notice about new
 * levels was shown; it has no default, as one that forgets would show the notice at every launch.
 *
 * Left out: syncing (`startSync`, requirement A1.6) and the covers (`startCovers`), which a later screen starts.
 */
class AppScreen(
    lane: CoroutineScope,
    makeSession: () -> AccountSession,
    private val portraits: PortraitPlaces,
    levelNoticeMark: LevelNoticeMark,
    selected: String? = null,
    listChoices: ChoiceStore = MemoryChoiceStore()
) {
    private val mutableAccount = MutableStateFlow<AccountState>(AccountState.Loading)

    /** Which account is shown: the sign-in screen while `SignedOut`, the browser for an account. */
    val account: StateFlow<AccountState> = mutableAccount.asStateFlow()

    private val session = SessionLane(lane, makeSession) { mutableAccount.value = AccountState.Unavailable(it) }

    /** Made before the browser, whose first action can be a refresh: it has to see the account as it was at launch. */
    private val noticeKeeper = CompletableDeferred<LevelNoticeKeeper>().also { keeper ->
        session.act { made -> keeper.complete(LevelNoticeKeeper.atLaunch(made.store.value, levelNoticeMark)) }
    }

    val signIn: SignInScreen = SignInScreen(session)

    /** Update Password, which the status bar offers after a refusal. */
    val password: PasswordScreen = PasswordScreen(session)

    val browser: BrowserScreen = BrowserScreen(session, selected, portraits, listChoices)

    /** The one-time notice about new levels, shown over the browser. */
    val levelNotice: LevelNoticeScreen = LevelNoticeScreen(session, noticeKeeper, browser)

    private val hasAppeared = AtomicBoolean(false)

    init {
        session.show(mutableAccount) { it.mode.map(AccountState.Companion::of) }
    }

    /** Shows the fictional demo account (the sign-in screen's "Try the Demo Account"). */
    fun startDemo() = session.act { made ->
        // Not while a sign-in is under way (`SignInState.canTryTheDemo`): its answer would leave the demo.
        if (made.isSigningIn.value) return@act
        portraits.clearDemo()
        made.startDemo()
    }

    /** The demo account with one more session, and the notice about new levels that lists it: for tests and a look. */
    fun startDemoWithLevelNotice() = session.act { made ->
        portraits.clearDemo()
        levelNotice.askInDemo()
        made.startDemo(DemoLevelNotice::addedTo)
    }

    /**
     * Shows the demo again, on the character `selected`, after Android ended the process while the demo was shown
     * (Stephen, 2026-12-10). The Apple app doesn't keep the demo: an activity, unlike a window, comes back on its own.
     */
    fun restoreDemo(selected: String?) = session.act { made ->
        browser.carryIntoDemo(selected)
        portraits.clearDemo()
        made.startDemo()
    }

    fun leaveDemo() = session.act(AccountSession::leaveDemo)

    /** Forgets the password and the site data; the user's own settings stay. */
    fun signOut() = session.act(AccountSession::signOut)

    /**
     * What the Apple app's window starts when it first appears: keeping boon PDFs and chronicle PDFs beside the
     * app's files. Once per run, whatever the number of calls, as an activity made again calls it again.
     */
    fun appeared() {
        if (!hasAppeared.compareAndSet(false, true)) return
        session.act(AccountSession::startBoons)
        session.act(AccountSession::startChronicles)
    }

    /** The app came back to the front: looks for sheets added or removed while it was away (`scenePhase`). */
    fun resumed() = session.act(AccountSession::lookForChronicleFiles)
}
