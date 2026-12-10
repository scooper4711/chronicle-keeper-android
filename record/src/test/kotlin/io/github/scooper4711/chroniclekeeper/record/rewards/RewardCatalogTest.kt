package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import io.github.scooper4711.chroniclekeeper.record.networking.HttpMethod
import io.github.scooper4711.chroniclekeeper.record.networking.InMemoryCredentialStore
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayClient
import io.github.scooper4711.chroniclekeeper.record.networking.StubHttpClient
import io.github.scooper4711.chroniclekeeper.record.networking.html
import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Reward catalog. The two tests of the repositories wait for storage (C8). */
class RewardCatalogTest {
    private val read = Instant.ofEpochSecond(1_780_000_000)
    private val day = Duration.ofDays(1)

    private fun offer(): RewardOffer =
        RewardOffer(checkNotNull(RewardPointType.parse("Game Rewards - SFS")), "Champion", "")

    @Test
    fun growsStaleAfterThirtyDays() {
        val catalog = RewardCatalog(listOf(offer()), read)
        assertFalse(catalog.isStale(read.plus(day.multipliedBy(29))))
        assertTrue(catalog.isStale(read.plus(day.multipliedBy(31))))
    }

    @Test
    fun anEmptyReadingGrowsStaleAfterADay() {
        val catalog = RewardCatalog(emptyList(), read)
        assertFalse(catalog.isStale(read.plus(day.dividedBy(2))))
        assertTrue(catalog.isStale(read.plus(day.multipliedBy(2))))
    }
}

/** Reading the reward lists from paizo.com, on a stand-in for it. */
class RewardCatalogClientTest {
    private fun stub(): StubHttpClient {
        val stub = StubHttpClient()
        val boons = Fixture.text("boons")
        stub.on("myAccount/rewards") { html(boons) }
        val lists = listOf(
            "Rewards.1." to "reward-list-chronicle-pfs2-ajax", "Rewards.2." to "reward-list-game-pfs2-ajax",
            "Rewards.4." to "reward-list-chronicle-sfs-ajax", "Rewards.5." to "reward-list-game-sfs-ajax"
        )
        for ((element, fixture) in lists) {
            val answer = Fixture.text(fixture)
            stub.on(element) { html(answer) }
        }
        return stub
    }

    @Test
    fun readsEveryFreeList() = runTest {
        val client = OrganizedPlayClient(stub(), InMemoryCredentialStore())
        val catalog = client.rewardCatalog()
        assertEquals(17, catalog.offers.size)
        assertEquals("PFS (2ed) Scenario #1\u201304: Bandits of Immenwood Boon A", catalog.offers.first().name)
        assertEquals("Acquisitives Champion", catalog.offers.last().name)
    }

    @Test
    fun onlyReads() = runTest {
        val stub = stub()
        OrganizedPlayClient(stub, InMemoryCredentialStore()).rewardCatalog()
        val requests = stub.sentRequests
        assertEquals(5, requests.size)
        assertEquals(setOf(HttpMethod.Get), requests.map { it.method }.toSet())
        assertTrue(requests.all { it.body == null })
        val opened = requests.drop(1)
        assertEquals(setOf("XMLHttpRequest"), opened.map { it.header("X-Requested-With").orEmpty() }.toSet())
        val firstQuery = opened.first().url.substringAfter("?", "")
        assertTrue(firstQuery.startsWith("_u=_1&"), firstQuery)
        assertFalse(requests.any { "Rewards.0." in it.url })
    }

    @Test
    fun aListThatDoesNotOpenFails() = runTest {
        val stub = stub()
        stub.on("Rewards.4.") { html("<p>Something else</p>") }
        val client = OrganizedPlayClient(stub, InMemoryCredentialStore())
        val error = assertFailsWith<ParsingError> { client.rewardCatalog() }
        assertEquals("Reading the list of Chronicle Boons - SFS", error.operation)
        assertEquals("the list has no table of rewards", error.reason)
    }
}
