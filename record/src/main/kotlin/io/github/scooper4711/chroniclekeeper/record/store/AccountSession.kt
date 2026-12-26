package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.adventures.CoverTable
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearching
import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import io.github.scooper4711.chroniclekeeper.record.demo.DemoChronicles
import io.github.scooper4711.chroniclekeeper.record.demo.DemoRewards
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayClient
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.KeptPassword
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Which account the app shows: the user's own (signed in or not), or the fictional demo account.
 *
 * Confined as the stores it makes are (see `CharacterStore`): every function must be called on `scope`'s
 * dispatcher, which runs one thing at a time and isn't the main thread, and the stores run their jobs in the same
 * scope. `mode`, `store`, `signInError` and `isSigningIn` are `StateFlow`s for the screens; `isDemo` and
 * `canRefresh` read only flows.
 *
 * Left out (requirements A1.1 and A1.6): `sync` and `startSync`, which sync the user's data through iCloud, and the
 * documents watcher that looks for sheets and boons again when iCloud Drive brings a change.
 *
 * **The password** of `signIn` goes only to the client's `signIn`, which has it kept once paizo.com accepts it. This
 * class never holds it.
 */
class AccountSession(
    private val live: LiveAccount,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.systemUTC()
) {
    /** Which account is shown. */
    sealed class Mode {
        data object SignedOut : Mode()

        data class SignedIn(val email: String) : Mode()

        data object Demo : Mode()
    }

    /**
     * The parts that reach paizo.com and the user's files, and what only the app module can do: draw the demo's
     * PDFs and trim the Organized Play card's.
     */
    // Eight fields: the Swift's four, the folder its `FileManager` gives, and the three drawings the app module makes.
    class LiveAccount(
        val client: OrganizedPlayClient,
        /** The kept account, the same one the client signs in with. */
        val password: KeptPassword,
        val repository: CharacterRepository,
        /** What the client tells of each refresh's requests, for the progress bar; null where nobody shows one. */
        val progress: RefreshProgress? = null,
        /**
         * Where the demo keeps its boons and chronicle sheets, and where the libraries go when the repository has no
         * folder: the Swift's `FileManager.default.temporaryDirectory`. The app passes its cache folder.
         */
        val temporaryFolder: File,
        /** Draws a demo boon's one-page PDF (`DemoBoons.Source`): the Swift's `DemoBoons.pdf(title:text:)`. */
        val drawBoon: (Boon) -> ByteArray,
        /** Draws a one-page PDF of text, for the demo's chronicle and character sheets: `DemoBoons.page`. */
        val drawPage: (String) -> ByteArray,
        /** Trims the card's PDF to the card: the Swift's `OrganizedPlayCardTrimmer.trim` (see `useCardSource`). */
        val trimCard: suspend (ByteArray) -> ByteArray
    )

    private val mutableMode = MutableStateFlow<Mode>(
        live.password.email?.let { Mode.SignedIn(it) } ?: Mode.SignedOut
    )
    val mode: StateFlow<Mode> = mutableMode.asStateFlow()

    /** The user's own account's store, kept for the whole run, also during the demo. */
    val liveStore: CharacterStore = live.client.let { client ->
        CharacterStore(live.repository, scope, { client.fetchAccount() }, clock)
    }

    private val mutableStore = MutableStateFlow(liveStore)
    val store: StateFlow<CharacterStore> = mutableStore.asStateFlow()

    private val mutableSignInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = mutableSignInError.asStateFlow()

    private val mutableIsSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = mutableIsSigningIn.asStateFlow()

    /**
     * The refresh the last sign-in started. Not in the Swift: signing out cancels it, and a sign-in waits for it to
     * be over, so paizo.com isn't asked any further for an account that signed out. A refresh a screen started
     * can't be canceled from here: the store drops what it reads and lets the next refresh start (`signOut`).
     */
    internal var signInRefresh: Job? = null
        private set

    /** Counts the sign-ins, so only the latest one ends `isSigningIn`. */
    private var signIns = 0

    init {
        liveStore.useRewardSource(live.client)
        liveStore.useCardSource(live.client, live.trimCard)
        liveStore.mutableRefreshProgress.value = live.progress
        liveStore.load()
    }

    val isDemo: Boolean
        get() = mode.value == Mode.Demo

    /** Starts keeping boon PDFs beside the app's files, and downloads the missing ones. */
    suspend fun startBoons() {
        if (liveStore.boonDownloads.value != null) return
        val local = live.repository.folder ?: live.temporaryFolder
        val library = BoonLibrary.under(local)
        liveStore.useBoonDownloads(BoonDownloads(library, live.client))
    }

    /** Starts keeping chronicle PDFs beside the app's files. */
    fun startChronicles() {
        if (liveStore.chronicleLibrary.value != null) return
        val local = live.repository.folder ?: live.temporaryFolder
        liveStore.useChronicleLibrary(ChronicleLibrary.under(local))
    }

    /** Looks for sheets added or removed while the app was in the background (#19). */
    fun lookForChronicleFiles() {
        store.value.locateChronicleFiles()
    }

    /**
     * Starts looking up the covers of the adventures in the user's sessions, in the catalog given. `table` holds the
     * covers of adventures without a number: the Swift's `CoverFinder` reads the one in its bundle, which the app
     * module passes here.
     */
    suspend fun startCovers(search: AdventureSearching, table: CoverTable = CoverTable.empty) {
        liveStore.useCoverFinder(CoverFinder(search, table))
    }

    /** Whether a refresh can start; a screen that watches it combines `mode` and the store's `isRefreshing`. */
    val canRefresh: Boolean
        get() = mode.value != Mode.SignedOut && !store.value.isRefreshing.value

    /** Reads the account because the user asked: after answers that got lost, the password may be sent once more. */
    suspend fun refreshAsAsked() {
        live.password.userAsked()
        store.value.refresh()
    }

    /** Signs in with new credentials, then reads the account. */
    suspend fun signIn(account: Credentials) {
        val attempt = ++signIns
        mutableIsSigningIn.value = true
        try {
            try {
                live.client.signIn(account)
                mutableSignInError.value = null
                show(Mode.SignedIn(account.email), liveStore)
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                mutableSignInError.value = FailureMessage.text(error)
                return
            }
            // The Swift's `await store.refresh()`, last in its `do`, which throws nothing.
            refreshAfterSignIn()
        } finally {
            if (attempt == signIns) mutableIsSigningIn.value = false
        }
    }

    /** Whether the account shown is the user's own and paizo.com refused its kept password, also before this launch. */
    val isPasswordRefused: Boolean
        get() = mode.value is Mode.SignedIn && live.password.isRefused

    /**
     * Signs in to the kept account with a new password, then reads it. The email is the kept one, never the caller's,
     * so one account's record can't come under another. What was read stays, whatever paizo.com answers.
     */
    suspend fun updatePassword(password: String) {
        val email = live.password.email ?: return
        signIn(Credentials(email, password))
    }

    /** Drops why the last sign-in failed, when the screen that showed it closes. */
    fun forgetSignInError() {
        mutableSignInError.value = null
    }

    /**
     * Reads the account just signed in to. A refresh an earlier sign-in started is over first: signing out canceled
     * it, and it may still be ending.
     */
    private suspend fun refreshAfterSignIn() {
        signInRefresh?.cancelAndJoin()
        val refreshing = store.value
        var started: Job? = null
        scope.launchKept({ job -> started = job; signInRefresh = job }) { refreshing.refresh() }
        started?.join()
    }

    /**
     * Forgets the password and the site data. The user's own settings stay. A password that can't be removed keeps
     * the account signed in, with the reason on its screen, as in the Apple app (#93): signing out anyway would say
     * signed out while the password stays on the device, to be found at the next start.
     */
    fun signOut() {
        try {
            live.password.forget()
        } catch (error: Exception) {
            liveStore.mutableErrorMessage.value = FailureMessage.text(error)
            return
        }
        // The refresh first: a request still under way could answer after the session was forgotten and set its
        // cookies again.
        signInRefresh?.cancel()
        live.client.signOut()
        liveStore.signOut()
        mutableStore.value = liveStore
        mutableMode.value = Mode.SignedOut
    }

    /**
     * Shows the fictional demo account, with its boons and chronicle sheets, in a store of its own; `change` can add to
     * what the account holds.
     */
    fun startDemo(change: (AccountSnapshot) -> AccountSnapshot = { it }) {
        val demo = CharacterStore(
            InMemoryCharacterRepository(DemoWealth.settings), scope, { change(DemoAccount.snapshot(now())) }, clock
        )
        demo.useRewardSource(DemoRewards.Source { now() })
        show(Mode.Demo, demo)
        val folder = File(live.temporaryFolder, DemoBoons.FOLDER)
        // The Swift's `try?`: a folder that can't be removed is used as it is.
        folder.deleteRecursively()
        val downloads = BoonDownloads(BoonLibrary(folder), DemoBoons.Source(live.drawBoon))
        val chronicleFolder = File(live.temporaryFolder, DemoChronicles.FOLDER)
        chronicleFolder.deleteRecursively()
        scope.launch {
            demo.refresh()
            demo.useBoonDownloads(downloads)
            val chronicles = ChronicleLibrary(chronicleFolder, clock)
            demo.attempt { DemoChronicles.addSheet(chronicles, live.drawPage) }
            demo.useChronicleLibrary(chronicles)
        }
    }

    fun leaveDemo() {
        if (!isDemo) return
        show(live.password.email?.let { Mode.SignedIn(it) } ?: Mode.SignedOut, liveStore)
    }

    private fun show(newMode: Mode, newStore: CharacterStore) {
        mutableMode.value = newMode
        mutableStore.value = newStore
        newStore.load()
    }

    /** The clock's moment cut to the second, as a snapshot and a reward catalog are saved. */
    private fun now(): Instant = clock.instant().truncatedTo(ChronoUnit.SECONDS)
}
