package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearchResults
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearching
import io.github.scooper4711.chroniclekeeper.record.catalog.Covers
import io.github.scooper4711.chroniclekeeper.record.catalog.StubSearch
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.networking.BoonSource
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.time.Duration
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertNotNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Runs a store test. The store's jobs run in a scope of their own, a child of the test's, on the test's dispatcher:
 * a job that fails fails the test, and the scope is canceled when the body ends, so a job left waiting (a held
 * search, a gated download) doesn't keep the test from ending. `context` can name another test dispatcher.
 */
fun storeTest(
    context: CoroutineContext = EmptyCoroutineContext,
    body: suspend TestScope.(CoroutineScope) -> Unit
) = runTest(context) {
    val storeScope = CoroutineScope(coroutineContext + Job(coroutineContext.job))
    try {
        body(storeScope)
    } finally {
        storeScope.cancel()
    }
}

/** The account the factory session belongs to: Sample Hero (123456-2001) with the default session. */
object SnapshotFactory {
    fun snapshot(boons: List<Boon> = emptyList()): AccountSnapshot = AccountSnapshot(
        characters = listOf(
            CharacterSummary("123456-2001", Campaign.Pathfinder2, "Sample Hero", emptyList(), emptyList())
        ),
        sessions = listOf(SessionFactory.session()),
        boons = boons,
        fetchedAt = SessionFactory.defaultDate
    )
}

/** A store on a repository, reading the account `fetch` gives, in the test's store scope. */
fun CoroutineScope.store(
    repository: CharacterRepository = InMemoryCharacterRepository(),
    fetch: suspend () -> AccountSnapshot = { SnapshotFactory.snapshot() }
): CharacterStore = CharacterStore(repository, this, fetch)

/** Something a fake waits for until the test opens it. Everything runs on the test's one thread. */
class Gate {
    private val opened = CompletableDeferred<Unit>()

    suspend fun pass() {
        opened.await()
    }

    fun open() {
        opened.complete(Unit)
    }
}

/** Counts the PDFs it hands out; boons whose reward ends in "locked" have none. */
class CountingBoonSource : BoonSource {
    val requests = mutableListOf<String>()

    override suspend fun pdf(boon: Boon): ByteArray? {
        requests.add(boon.id)
        return if (boon.id.endsWith("locked")) null else STORED_PDF
    }
}

/** Hands out a PDF for each boon only once let go, so a test can look at the store while the downloads wait. */
class GatedBoonSource : BoonSource {
    private val gate = Gate()
    var requests = 0
        private set

    override suspend fun pdf(boon: Boon): ByteArray? {
        requests += 1
        gate.pass()
        return STORED_PDF
    }

    fun open() = gate.open()
}

val STORED_PDF: ByteArray = "%PDF-1.4 a boon".toByteArray()

/** Answers as `StubSearch` on the catalog does, but only once released. */
class HeldSearch : AdventureSearching {
    private val gate = Gate()
    private val answers = StubSearch(Covers.catalog)

    override suspend fun adventures(matching: String, campaigns: List<Campaign>): AdventureSearchResults {
        gate.pass()
        return answers.adventures(matching, campaigns)
    }

    fun release() = gate.open()
}

/** The account a store reads, which a test changes to stand for a GM reporting or moving a session. */
class AccountBox(sessions: List<PlayedSession>) {
    var value: AccountSnapshot = account(sessions)
        private set

    /** paizo.com's list from now on, as after a corrected report. */
    fun replace(sessions: List<PlayedSession>) {
        value = account(sessions)
    }

    private fun account(sessions: List<PlayedSession>) = AccountSnapshot(
        UnreportedFactory.characters, sessions, fetchedAt = SessionFactory.defaultDate + Duration.ofDays(6)
    )
}

/** The character with this number in the store's roster. */
fun record(number: String, store: CharacterStore): CharacterRecord =
    assertNotNull(store.roster.value.characters.firstOrNull { it.id == number })
