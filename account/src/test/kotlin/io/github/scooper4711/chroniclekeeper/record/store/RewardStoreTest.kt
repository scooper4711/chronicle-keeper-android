package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoRewards
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalogSource
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayError
import io.github.scooper4711.chroniclekeeper.record.rewards.RewardConditions
import io.github.scooper4711.chroniclekeeper.record.rewards.RewardFactory
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope

/** Hands out a catalog, or fails, and counts how often it was asked. */
private class StubRewardSource(catalog: RewardCatalog) : RewardCatalogSource {
    private var answer: Result<RewardCatalog> = Result.success(catalog)
    var timesAsked = 0
        private set

    fun answer(result: Result<RewardCatalog>) {
        answer = result
    }

    override suspend fun rewardCatalog(): RewardCatalog {
        timesAsked += 1
        return answer.getOrThrow()
    }
}

/** The store's reward lists. */
class RewardStoreTest {
    private val number = "123456-2001"
    private val doctor = "PFS (2ed) Scenario #6-03: Is There a Doctor in the House?"
    private val now = Instant.parse("2026-12-01T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private fun catalog(readDaysAgo: Long = 0, names: List<String>? = null): RewardCatalog {
        val offers = RewardConditions.offers().filter { names?.contains(it.name) ?: true }
        return RewardCatalog(offers, now - Duration.ofDays(readDaysAgo))
    }

    /** One character who played #6-03 and has the boons named. */
    private fun snapshot(
        owning: List<String> = emptyList(),
        characters: List<String> = listOf("Sample Hero")
    ): AccountSnapshot {
        val summaries = characters.mapIndexed { index, name ->
            CharacterSummary("123456-200${index + 1}", Campaign.Pathfinder2, name, emptyList(), emptyList())
        }
        return AccountSnapshot(
            characters = summaries,
            sessions = listOf(SessionFactory.session(title = "#6-03: Sample Scenario 3")),
            boons = owning.map { RewardFactory.boon(it) },
            fetchedAt = SessionFactory.defaultDate
        )
    }

    private fun CoroutineScope.store(
        repository: CharacterRepository = InMemoryCharacterRepository(),
        source: RewardCatalogSource,
        account: AccountSnapshot
    ): CharacterStore {
        val store = CharacterStore(repository, this, { account }, clock)
        store.useRewardSource(source)
        return store
    }

    @Test
    fun aRefreshReadsTheLists() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val source = StubRewardSource(catalog())
        val store = scope.store(repository, source, snapshot())
        assertTrue(store.claimableRewards(number).isEmpty())
        store.refresh()
        store.waitForRewards()
        assertEquals(listOf(doctor), store.claimableRewards(number).map { it.title })
        assertEquals(333, repository.loadRewardCatalog()?.offers?.size)
        assertEquals(1, source.timesAsked)
    }

    @Test
    fun freshListsAreNotReadAgain() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveRewardCatalog(catalog(readDaysAgo = 3))
        repository.saveSnapshot(snapshot())
        val source = StubRewardSource(catalog())
        val store = scope.store(repository, source, snapshot())
        store.load()
        assertEquals(listOf(doctor), store.claimableRewards(number).map { it.title })
        store.refresh()
        store.waitForRewards()
        assertEquals(0, source.timesAsked)
    }

    @Test
    fun oldListsAreReadAgain() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveRewardCatalog(catalog(readDaysAgo = 31, names = listOf("Wayfinder")))
        val source = StubRewardSource(catalog())
        val store = scope.store(repository, source, snapshot())
        store.load()
        store.refresh()
        assertTrue(store.claimableRewards(number).isEmpty())
        store.waitForRewards()
        assertEquals(1, source.timesAsked)
        assertEquals(listOf(doctor), store.claimableRewards(number).map { it.title })
    }

    @Test
    fun aFailedReadingKeepsTheSavedLists() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val old = catalog(readDaysAgo = 40)
        repository.saveRewardCatalog(old)
        val source = StubRewardSource(old)
        source.answer(Result.failure(OrganizedPlayError.NoCredentials()))
        val store = scope.store(repository, source, snapshot())
        store.load()
        store.refresh()
        store.waitForRewards()
        assertEquals(1, source.timesAsked)
        assertNull(store.errorMessage.value)
        assertEquals(old, repository.loadRewardCatalog())
        assertEquals(listOf(doctor), store.claimableRewards(number).map { it.title })
    }

    @Test
    fun anEmptyReading() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val old = catalog(readDaysAgo = 40)
        repository.saveRewardCatalog(old)
        val empty = RewardCatalog(emptyList(), now)
        val kept = scope.store(repository, StubRewardSource(empty), snapshot())
        kept.load()
        kept.refresh()
        kept.waitForRewards()
        assertEquals(old, repository.loadRewardCatalog())

        val bare = InMemoryCharacterRepository()
        val first = scope.store(bare, StubRewardSource(empty), snapshot())
        first.refresh()
        first.waitForRewards()
        assertEquals(empty, bare.loadRewardCatalog())
        assertTrue(first.claimableRewards(number).isEmpty())
    }

    @Test
    fun nothingIsReadWithoutAnAccountOrASource() = storeTest { scope ->
        val source = StubRewardSource(catalog())
        val failing = CharacterStore(InMemoryCharacterRepository(), scope, { throw OrganizedPlayError.NoCredentials() })
        failing.useRewardSource(source)
        failing.refresh()
        failing.waitForRewards()
        assertEquals(0, source.timesAsked)

        val account = snapshot()
        val sourceless = CharacterStore(InMemoryCharacterRepository(), scope, { account }, clock)
        sourceless.refresh()
        sourceless.waitForRewards()
        assertTrue(sourceless.claimableRewards.value.isEmpty())
    }

    @Test
    fun aClaimedBoonIsNoLongerSignaled() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveRewardCatalog(catalog(readDaysAgo = 1))
        repository.saveSnapshot(snapshot())
        val store = scope.store(repository, StubRewardSource(catalog()), snapshot(owning = listOf(doctor)))
        store.load()
        assertEquals(1, store.claimableRewards(number).size)
        store.refresh()
        assertTrue(store.claimableRewards(number).isEmpty())
    }

    @Test
    fun namesakesGetNoSignals() = storeTest { scope ->
        val account = snapshot(characters = listOf("Sample Hero", "sample hero"))
        val store = scope.store(source = StubRewardSource(catalog()), account = account)
        store.refresh()
        store.waitForRewards()
        assertTrue(store.claimableRewards.value.isEmpty())
    }

    @Test
    fun signingOut() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val store = scope.store(repository, StubRewardSource(catalog()), snapshot())
        store.refresh()
        store.waitForRewards()
        store.refresh()
        store.signOut()
        assertTrue(store.claimableRewards.value.isEmpty())
        assertNull(store.rewardFetch)
        assertEquals(333, repository.loadRewardCatalog()?.offers?.size)
    }

    @Test
    fun theDemoHasRewardsToClaim() = storeTest { scope ->
        val account = DemoAccount.snapshot(fetchedAt = now)
        val store = scope.store(source = DemoRewards.Source { now }, account = account)
        store.refresh()
        store.waitForRewards()
        val valeria = store.claimableRewards("${DemoAccount.PLAYER_NUMBER}-2001")
        assertEquals(
            listOf(
                "PFS (2ed) Scenario #6-05: Ashes Over Highhelm: Boon A or Boon B",
                "PFS (2ed) Scenario #6-09: Glass Sea Pearl",
                "Rugged Mentor (Horizon Hunters)"
            ),
            valeria.map { it.title }
        )
        val pip = store.claimableRewards("${DemoAccount.PLAYER_NUMBER}-2002")
        assertEquals(listOf("Wayfinder"), pip.map { it.title })
        val morrow = store.claimableRewards("${DemoAccount.PLAYER_NUMBER}-2003")
        assertEquals(listOf("Wayfinder"), morrow.map { it.title })
        assertEquals(5, store.claimableRewards.value.size)
    }

    /** A canceled reading keeps nothing and says nothing, and the next refresh reads again. */
    @Test
    fun aReadingCanceledBySigningOutKeepsNothing() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val gate = Gate()
        val source = object : RewardCatalogSource {
            override suspend fun rewardCatalog(): RewardCatalog {
                gate.pass()
                return catalog()
            }
        }
        val store = scope.store(repository, source, snapshot())
        store.refresh()
        testScheduler.runCurrent()
        val reading = store.rewardFetch
        store.signOut()
        gate.open()
        reading?.join()
        assertNull(repository.loadRewardCatalog())
        assertNull(store.errorMessage.value)
    }
}
