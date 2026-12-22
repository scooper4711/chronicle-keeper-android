package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardSource
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.catalog.adventureEntry
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalogSource
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.rewards.RewardEligibility
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import java.io.File
import java.time.Clock
import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive

/**
 * What the app shows: the roster, built from the saved site data and the user's settings.
 *
 * **One at a time.** The Swift class is `@MainActor`, and every read and write of its state happens on that one
 * thread, which is what makes the refresh, the boon downloads, the cover pass, the reward reading and signing out
 * safe to race. This class is confined the same way: every function must be called on `scope`'s dispatcher, which
 * must run one thing at a time. Its jobs are launched in `scope` through `launchKept`, so they are kept before they
 * run, also on a dispatcher that runs a new job at once. On such a dispatcher a job's work up to its first wait runs
 * inside the call that started it, where a Swift `Task` starts later: nothing here depends on which.
 *
 * **Not the main thread.** Loading, every `update` (two files written and synced), each boon's PDF and the
 * libraries' listings read and write files, which Android's main thread mustn't wait for. The app gives the store a
 * lane of its own, `Dispatchers.IO.limitedParallelism(1)`: one thing at a time, on a thread that may wait. Tests pass
 * a test dispatcher. A screen therefore calls the store's functions in that lane, and reads the store from its own
 * thread only through the `StateFlow`s: every plain getter here and in the extensions (`settings(number)`,
 * `cover(session)`, `accessLinks`, `sheetReading`, `hasSheet` and the like) reads nothing but flows, so it is safe
 * from any thread, and what it gives is current once the flows it reads have settled. The plain properties
 * (`snapshot`, the kept jobs, `signOuts`) are the lane's alone.
 *
 * Each `public private(set)` or `public internal(set)` property of the Swift is a read-only `StateFlow` here. Its
 * `MutableStateFlow` is private, or internal where the Swift's setter is internal for its extensions. `covers`,
 * `cardTitle` and `isDownloadingBoons`, which the Swift computes, are flows too, so a screen sees them change.
 *
 * Left out (requirements A1.1, A1.6 and A2.2): `onLocalChange`, `allSettings` and `applyRemote`, which exist for
 * syncing, and `sheetReader`, which reads a sheet's PDF.
 */
// Four arguments: the Swift's two, the scope its tasks run in, and the clock its `Date()` reads.
class CharacterStore(
    internal val repository: CharacterRepository,
    internal val scope: CoroutineScope,
    private val fetchAccount: suspend () -> AccountSnapshot,
    internal val clock: Clock = Clock.systemUTC()
) {
    private val mutableRoster = MutableStateFlow(CharacterRoster(emptyList(), emptyList()))
    val roster: StateFlow<CharacterRoster> = mutableRoster.asStateFlow()

    private val mutableLastRefresh = MutableStateFlow<Instant?>(null)
    val lastRefresh: StateFlow<Instant?> = mutableLastRefresh.asStateFlow()

    private val mutableIsRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = mutableIsRefreshing.asStateFlow()

    internal val mutableErrorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = mutableErrorMessage.asStateFlow()

    /** Each boon's PDF that is in the boon library, by `Boon.id`. */
    internal val mutableBoonFiles = MutableStateFlow<Map<String, File>>(emptyMap())
    val boonFiles: StateFlow<Map<String, File>> = mutableBoonFiles.asStateFlow()

    /** Boons paizo.com wouldn't hand over as a PDF yet, by `Boon.id`. */
    internal val mutableUnavailableBoons = MutableStateFlow<Set<String>>(emptySet())
    val unavailableBoons: StateFlow<Set<String>> = mutableUnavailableBoons.asStateFlow()

    /** How far the boon downloads have come; null when none are under way (R1.7). */
    internal val mutableBoonDownload = MutableStateFlow<BoonDownloadCount?>(null)
    val boonDownload: StateFlow<BoonDownloadCount?> = mutableBoonDownload.asStateFlow()

    private val mutableIsDownloadingBoons = MutableStateFlow(false)

    /** Whether boon downloads are under way: the Swift's `boonFetch != nil`, as a flow. */
    val isDownloadingBoons: StateFlow<Boolean> = mutableIsDownloadingBoons.asStateFlow()

    /** The boon downloads under way, after a refresh and apart from it, which signing out stops. */
    internal var boonFetch: Job? = null
        set(value) {
            field = value
            mutableIsDownloadingBoons.value = value != null
        }

    /** A refresh came during the boon downloads, so the run looks for boons that are still missing when it ends. */
    internal var boonsToRecheck = false

    /** Where boon PDFs are kept and where they come from; null until the app has given them. */
    internal val mutableBoonDownloads = MutableStateFlow<BoonDownloads?>(null)
    val boonDownloads: StateFlow<BoonDownloads?> = mutableBoonDownloads.asStateFlow()

    /** Each session's chronicle PDF that is in the chronicle library, keyed by the session's own ID. */
    internal val mutableChronicleFiles = MutableStateFlow<Map<String, File>>(emptyMap())
    val chronicleFiles: StateFlow<Map<String, File>> = mutableChronicleFiles.asStateFlow()

    /** Each character's sheet kept as a file (R3.3), by character number; a character with a link has none. */
    internal val mutableCharacterSheetFiles = MutableStateFlow<Map<String, CharacterSheetFile>>(emptyMap())
    val characterSheetFiles: StateFlow<Map<String, CharacterSheetFile>> = mutableCharacterSheetFiles.asStateFlow()

    /** Where chronicle PDFs are kept; null until the app has given it. */
    internal val mutableChronicleLibrary = MutableStateFlow<ChronicleLibrary?>(null)
    val chronicleLibrary: StateFlow<ChronicleLibrary?> = mutableChronicleLibrary.asStateFlow()

    /** The player's Organized Play ID card, trimmed to the card; null before a refresh has read one. */
    internal val mutableCardPDF = MutableStateFlow<ByteArray?>(null)
    val cardPDF: StateFlow<ByteArray?> = mutableCardPDF.asStateFlow()

    private val mutableCardTitle = MutableStateFlow<String?>(null)

    /** What the card's button calls it: "Venture-Captain", "Organized Play"; null before a refresh has read one. */
    val cardTitle: StateFlow<String?> = mutableCardTitle.asStateFlow()

    internal var cardSource: OrganizedPlayCardSource? = null

    /** Trims the card's PDF to the card; the app module's, as it needs a PDF library (see `useCardSource`). */
    internal var cardTrimmer: suspend (ByteArray) -> ByteArray = { it }

    /** How far a refresh has read paizo.com (R1.18); null for an account that reads nothing, such as the demo. */
    internal val mutableRefreshProgress = MutableStateFlow<RefreshProgress?>(null)
    val refreshProgress: StateFlow<RefreshProgress?> = mutableRefreshProgress.asStateFlow()

    /**
     * Grows with each sign-out, so work that was waiting on the network when the user signed out saves nothing of
     * the account it read: the files it would write are the ones signing out removed.
     */
    internal var signOuts = 0

    /** What each character may claim of the free rewards, by character number (see `CharacterStoreRewards`). */
    internal val mutableClaimableRewards = MutableStateFlow<Map<String, List<ClaimableReward>>>(emptyMap())
    val claimableRewards: StateFlow<Map<String, List<ClaimableReward>>> = mutableClaimableRewards.asStateFlow()
    internal var rewardSource: RewardCatalogSource? = null
    internal var rewardCatalog: RewardCatalog? = null
    internal var rewardEligibility: RewardEligibility? = null
    internal var rewardFetch: Job? = null

    /** Looks covers up; null for an account that has none to find, such as the demo. */
    internal var coverFinder: CoverFinder? = null
        private set

    /** The cover pass under way, which signing out stops. */
    internal var coverPass: Job? = null
        private set

    /** The lookup of unreported sheets' adventures under way (see `CharacterStoreUnreported`). */
    internal var namingPass: Job? = null

    private val mutableCovers = MutableStateFlow<Map<String, String>>(emptyMap())

    /** The covers saved with the account, by adventure: the Swift's computed `covers`, as a flow. */
    val covers: StateFlow<Map<String, String>> = mutableCovers.asStateFlow()

    internal var snapshot: AccountSnapshot? = null
        set(value) {
            field = value
            mutableCovers.value = value?.covers.orEmpty()
            mutableCardTitle.value = value?.card?.title
        }

    private val mutableAllSettings = MutableStateFlow<Map<String, CharacterSettings>>(emptyMap())

    /**
     * Every character's settings as they were last read or changed, by character number. The Swift's `settings`
     * is private there and watched through the class; a flow here, so a screen sees a change and can read it
     * from its own thread.
     */
    val allSettings: StateFlow<Map<String, CharacterSettings>> = mutableAllSettings.asStateFlow()

    /** Why the user's settings couldn't be read, or null when they were (see `loadSettings`). */
    private var unreadableSettings: String? = null
        set(value) {
            field = value
            mutableCanSaveSettings.value = value == null
        }

    private val mutableCanSaveSettings = MutableStateFlow(true)

    private val mutableSettingsAreFromNewerVersion = MutableStateFlow(false)

    /**
     * Whether the user's settings couldn't be read because a newer version of the app wrote them, so a screen can
     * say to update the app. Not in the Swift: Android's repository tells the two apart (`RepositoryError`).
     */
    val settingsAreFromNewerVersion: StateFlow<Boolean> = mutableSettingsAreFromNewerVersion.asStateFlow()

    /** Whether the user's settings were read, so changes to them can be saved. */
    val canSaveSettings: StateFlow<Boolean> = mutableCanSaveSettings.asStateFlow()

    private val unsavedMessage: String
        get() = "${unreadableSettings.orEmpty()} Changes to notes, corrections and the ledger aren't saved until " +
            "it can be read."

    /** Shows what was saved last time, without touching the network. */
    fun load() {
        mutableErrorMessage.value = null
        loadSnapshot()
        loadSettings()
        rebuild()
        locateChronicleFiles()
        loadRewardCatalog()
        loadCard()
    }

    private fun loadSnapshot() {
        try {
            snapshot = repository.loadSnapshot()
            mutableLastRefresh.value = snapshot?.fetchedAt
            locateBoonFiles()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableErrorMessage.value = FailureMessage.text(error)
        }
    }

    /**
     * Reads the user's settings. When they can't be read, nothing is saved until they can: saving the little that
     * was read would overwrite the files.
     */
    private fun loadSettings() {
        try {
            mutableAllSettings.value = repository.loadSettings()
            unreadableSettings = null
            mutableSettingsAreFromNewerVersion.value = false
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            unreadableSettings = FailureMessage.text(error)
            mutableSettingsAreFromNewerVersion.value = (error as? RepositoryError)?.isFromNewerVersion == true
            mutableErrorMessage.value = unsavedMessage
        }
    }

    /**
     * Reads the account again, then starts looking up the covers of any adventures that are new, without waiting
     * for them: a first pass over a long history takes a while, and signing in shouldn't. The saved data stays as
     * it was when reading fails.
     */
    suspend fun refresh() {
        readAccount()
        startCoverPass()
        nameUnreportedSheets()
        startRewardFetch()
    }

    private suspend fun readAccount() {
        if (mutableIsRefreshing.value) return
        mutableIsRefreshing.value = true
        val signOutsBefore = signOuts
        try {
            if (!readAndSave()) return
            downloadCard()
            // A new user may have hundreds: they download after the refresh, which ends here (R1.7).
            startBoonDownloads()
        } finally {
            // Signing out ended this refresh for everyone else, and another may have begun since: that one's to end.
            if (signOuts == signOutsBefore) mutableIsRefreshing.value = false
        }
    }

    /**
     * The Swift's `do` block of `readAccount`: fetches the account and saves it unless the user signed out while it
     * was read. False when the refresh ends here.
     */
    private suspend fun readAndSave(): Boolean {
        refreshProgress.value?.reset()
        val signOutsBefore = signOuts
        try {
            val read = fetchAccount()
            if (signOuts != signOutsBefore) return false
            val fresh = read.copy(covers = snapshot?.covers.orEmpty())
            repository.saveSnapshot(fresh)
            snapshot = fresh
            mutableLastRefresh.value = fresh.fetchedAt
            mutableErrorMessage.value = null
            rebuild()
            // Only a roster just read from paizo.com says a session moved: another device's may be older (#55).
            followMovedSessions()
            locateChronicleFiles()
            findClaimableRewards()
        } catch (error: Exception) {
            // Only this refresh's own cancellation goes through: a timeout inside the fetch is a failure like another.
            currentCoroutineContext().ensureActive()
            mutableErrorMessage.value = FailureMessage.text(error)
            return false
        }
        return true
    }

    /**
     * Starts looking covers up, beginning with the adventures of the account that is already saved, and waits for
     * that pass.
     */
    suspend fun useCoverFinder(finder: CoverFinder) {
        coverFinder = finder
        startCoverPass()
        nameUnreportedSheets()
        waitForCovers()
    }

    /** Waits for the cover pass under way, if there is one. */
    internal suspend fun waitForCovers() {
        coverPass?.join()
    }

    /** Where the cover of a session's adventure is, as text, once it has been looked up. */
    fun cover(session: PlayedSession): String? = covers.value[session.adventureEntry.id]

    /**
     * Looks up the cover of each adventure in the sessions that has none yet and saves them with the account, so
     * that showing one later asks nobody. A numbered adventure the catalog doesn't have is asked for again next time.
     * One pass runs at a time; adventures that are new while it runs wait for the next refresh.
     */
    private fun startCoverPass() {
        val finder = coverFinder ?: return
        if (coverPass != null) return
        val adventures = adventuresWithoutCover().take(COVERS_PER_PASS)
        if (adventures.isEmpty()) return
        scope.launchKept({ coverPass = it }) {
            keep(finder.covers(adventures))
        }
    }

    /**
     * Adds the covers a pass found to the account as it is now, which loading it again during the pass may have
     * replaced, and saves them. A pass that signing out canceled keeps nothing.
     */
    private suspend fun keep(found: Map<String, String>) {
        if (!currentCoroutineContext().isActive) return
        coverPass = null
        val current = snapshot
        if (found.isEmpty() || current == null) return
        val merged = current.copy(covers = current.covers + found)
        snapshot = merged
        attempt { repository.saveSnapshot(merged) }
    }

    private fun adventuresWithoutCover(): List<AdventureEntry> {
        val known = covers.value.keys.toMutableSet()
        return snapshot?.sessions.orEmpty().map { it.adventureEntry }.filter { known.add(it.id) }
    }

    /** Forgets the site data (the user's settings stay). */
    fun signOut() {
        signOuts += 1
        // Not in the Swift, where a refresh still reading keeps the next sign-in's refresh from starting: what it
        // reads is dropped (`readAndSave`), so for the screens and for the next refresh it is over now.
        mutableIsRefreshing.value = false
        coverPass?.cancel()
        coverPass = null
        namingPass?.cancel()
        namingPass = null
        stopRewardFetch()
        stopBoonDownloads()
        attempt { repository.deleteSnapshot() }
        snapshot = null
        mutableLastRefresh.value = null
        mutableBoonFiles.value = emptyMap()
        mutableUnavailableBoons.value = emptySet()
        mutableChronicleFiles.value = emptyMap()
        mutableCharacterSheetFiles.value = emptyMap()
        mutableCardPDF.value = null
        rebuild()
        findClaimableRewards()
    }

    fun settings(number: String): CharacterSettings = allSettings.value[number] ?: CharacterSettings()

    /**
     * Changes one character's settings and saves them, when the change changed something. `change` returns the
     * changed copy. A character without settings gets none from a change that changes nothing.
     */
    fun update(number: String, change: (CharacterSettings) -> CharacterSettings) {
        updateAll { all ->
            val before = all[number] ?: CharacterSettings()
            val changed = change(before)
            if (changed == before) all else all + (number to changed)
        }
    }

    /**
     * Changes several characters' settings as one and saves once, so a stop between the steps of a move can't save
     * half of it (#215 there): one character without what it gave, the other without what it took. Nothing is saved
     * when nothing changed.
     */
    internal fun updateAll(change: (Map<String, CharacterSettings>) -> Map<String, CharacterSettings>) {
        if (unreadableSettings != null) {
            mutableErrorMessage.value = unsavedMessage
            return
        }
        val changed = change(allSettings.value)
        if (changed == allSettings.value) return
        mutableAllSettings.value = changed
        saveSettings()
    }

    private fun saveSettings() {
        try {
            repository.saveSettings(allSettings.value)
            mutableErrorMessage.value = null
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableErrorMessage.value = FailureMessage.text(error)
        }
        rebuild()
    }

    /** Runs work that may fail, showing its error the way a failed refresh shows; null when it failed. */
    fun <T> attempt(work: () -> T): T? =
        try {
            work()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableErrorMessage.value = FailureMessage.text(error)
            null
        }

    /** Shows a failure that happened away from any call to `attempt`. */
    fun reportFailure(error: Throwable) {
        mutableErrorMessage.value = FailureMessage.text(error)
    }

    private fun rebuild() {
        val built = CharacterRoster(
            snapshot?.characters.orEmpty(), snapshot?.sessions.orEmpty(), allSettings.value
        )
        mutableRoster.value = built.attaching(snapshot?.boons.orEmpty())
    }

    companion object {
        /**
         * The adventures one pass asks for at most, so that a long history doesn't use up the requests the catalog
         * allows an address in a few minutes; the rest follow on later refreshes.
         */
        const val COVERS_PER_PASS = 100
    }
}
