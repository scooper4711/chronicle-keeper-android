package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import java.io.File
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.io.TempDir

/** The two tests of `RewardCatalogTests` that need a repository. The moment is a whole second: it is saved to it. */
class RewardCatalogTest {
    @TempDir
    lateinit var base: File

    private val read = Instant.ofEpochSecond(1_780_000_000)

    private fun offer(): RewardOffer =
        RewardOffer(checkNotNull(RewardPointType.parse("Game Rewards - SFS")), "Champion", "")

    @Test
    fun theFileRepositoryKeepsTheLists() {
        val repository = FileCharacterRepository(File(base, "rewards"))
        assertNull(repository.loadRewardCatalog())
        val catalog = RewardCatalog(offers = listOf(offer()), fetchedAt = read)
        repository.saveRewardCatalog(catalog)
        repository.deleteSnapshot()
        assertEquals(catalog, repository.loadRewardCatalog())
    }

    @Test
    fun theInMemoryRepositoryKeepsTheLists() {
        val repository = InMemoryCharacterRepository()
        assertNull(repository.loadRewardCatalog())
        val catalog = RewardCatalog(offers = listOf(offer()), fetchedAt = read)
        repository.saveRewardCatalog(catalog)
        assertEquals(catalog, repository.loadRewardCatalog())
    }
}
