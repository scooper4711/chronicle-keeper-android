package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNoticeMark
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import io.github.scooper4711.chroniclekeeper.record.store.Gate
import io.github.scooper4711.chroniclekeeper.record.store.SAMPLE_PASSWORD
import io.github.scooper4711.chroniclekeeper.record.store.accountStub
import io.github.scooper4711.chroniclekeeper.record.store.liveAccount
import io.github.scooper4711.tabletopkit.accounts.Credentials
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.accounts.InMemoryRefusalMark
import io.github.scooper4711.tabletopkit.accounts.KeptPassword
import io.github.scooper4711.tabletopkit.accounts.RefusalMark
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import java.io.File
import kotlinx.coroutines.CoroutineScope

/** The demo's pictures' folder in a test's folder, beside the user's `Portraits`. */
const val DEMO_PORTRAITS = "DemoPortraits"

/** The made-up account the tests sign in with. */
val sampleCredentials = Credentials(email = "player@example.com", password = SAMPLE_PASSWORD)

/**
 * The app's screen and the session it made, for a test: the session on paizo.com as `http` answers it, with the
 * account in `credentials` saved or none, in the store test's scope as its lane.
 */
class ScreenFixture(
    lane: CoroutineScope,
    folder: File,
    setup: Setup = Setup()
) {
    /** What a test changes of the account the session is made on. */
    class Setup(
        val http: HttpClient = accountStub(),
        val credentials: InMemoryCredentialStore = InMemoryCredentialStore(),
        val repository: CharacterRepository = InMemoryCharacterRepository(),
        val progress: RefreshProgress? = null,
        val selected: String? = null,
        val listChoices: ChoiceStore = MemoryChoiceStore(),
        val levelNoticeMark: LevelNoticeMark = MemoryLevelNoticeMark(),
        val mark: RefusalMark = InMemoryRefusalMark(),
        val demiplane: DemiplanePictures = DemiplanePictures { error("this test asks Demiplane for nothing") }
    )

    /** The session, once the lane has made it. */
    lateinit var session: AccountSession
        private set

    val app = AppScreen(
        lane,
        {
            val password = KeptPassword(setup.credentials, setup.mark)
            val live = liveAccount(setup.http, folder, password, setup.repository, setup.progress)
            session = AccountSession(live, lane)
            session
        },
        PortraitPlaces(PortraitStore.under(folder), PortraitStore(File(folder, DEMO_PORTRAITS)), setup.demiplane),
        setup.levelNoticeMark,
        setup.selected,
        setup.listChoices
    )

    val signIn: SignInScreen
        get() = app.signIn

    val password: PasswordScreen
        get() = app.password

    val browser: BrowserScreen
        get() = app.browser

    /** Every value the screens show now, to look for what they must never show. */
    val shown: List<Any?>
        get() = listOf(
            app.account.value, signIn.state.value, signIn.email.value, browser.sidebar.value, browser.detail.value,
            browser.status.value, browser.toolbar.value, browser.isDemo.value, browser.accountMenu.value
        )
}

/** The notice's mark for one test. */
class MemoryLevelNoticeMark : LevelNoticeMark {
    override var isSet = false
        private set

    override fun set() {
        isSet = true
    }
}

/** An app screen with the made-up account saved, as after an earlier sign-in. */
fun signedInSetup(http: HttpClient = accountStub()) =
    ScreenFixture.Setup(http = http, credentials = InMemoryCredentialStore(sampleCredentials))

/**
 * Holds every request whose address holds `fragment` while the test holds them, and lets them all go on `release`;
 * answers the rest at once. Everything runs on the test's one thread.
 */
class HoldingHttpClient(private val inner: HttpClient, private val fragment: String) : HttpClient {
    private var gate: Gate? = null

    /**
     * The same holding, also for a sign-in's own session: the clients these tests wrap keep no cookies, so their fresh
     * session is themselves. The forgetting is passed on.
     */
    override fun freshSession(): HttpClient =
        if (inner.freshSession() === inner) this else error("these tests wrap a cookieless client")

    override fun forgetSession() = inner.forgetSession()

    fun hold() {
        gate = Gate()
    }

    fun release() {
        gate?.open()
        gate = null
    }

    override suspend fun send(request: HttpRequest): HttpResponse {
        if (fragment in request.url) gate?.pass()
        return inner.send(request)
    }
}
