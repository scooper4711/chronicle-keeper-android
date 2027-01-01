package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.LinkFactory
import io.github.scooper4711.chroniclekeeper.record.wealth.LinkFactory.FRIEND
import io.github.scooper4711.chroniclekeeper.record.wealth.LinkFactory.HERO
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope

/**
 * Linking a purchase through the store (R5.10), on `LinkFactory`'s account, whose characters stand for the Swift
 * factory's. The Swift also checks which characters were reported for syncing (`onLocalChange`), which
 * Android leaves out (A1.6): the first test checks the friend's ledger was saved instead.
 */
class AccessLinkStoreTest {
    private val cannon = AccessLink(LinkFactory.cannon)

    /** A repository with these purchases in the characters' ledgers. */
    private fun repository(purchases: Map<String, List<Purchase>>): InMemoryCharacterRepository =
        InMemoryCharacterRepository(
            purchases.mapValues { (_, list) ->
                CharacterSettings(wealth = list.fold(CharacterWealth()) { wealth, purchase -> wealth.add(purchase) })
            }
        )

    /** A store holding `LinkFactory`'s account, with the purchases the repository has. */
    private suspend fun CoroutineScope.linkStore(repository: InMemoryCharacterRepository): CharacterStore {
        val characters = LinkFactory.roster().characters
        val account = SnapshotFactory.snapshot(listOf(LinkFactory.cannon, LinkFactory.gear, LinkFactory.beacon)).copy(
            characters = characters.map { it.summary },
            sessions = characters.flatMap { record -> record.sessions.map { it.session } }
        )
        val store = store(repository) { account }
        store.load()
        store.refresh()
        return store
    }

    private fun link(id: String, number: String, store: CharacterStore): AccessLink? =
        store.settings(number).wealth.purchases[id]?.accessLink

    @Test
    fun linkingABoonMovesItFromAnotherCharactersPurchase() = storeTest { scope ->
        val repository = repository(
            mapOf(HERO to listOf(LinkFactory.purchase("gun")), FRIEND to listOf(LinkFactory.purchase("shot", cannon)))
        )
        val store = scope.linkStore(repository)
        store.link("gun", HERO, cannon)
        assertEquals(cannon, link("gun", HERO, store))
        assertNull(link("shot", FRIEND, store))
        assertNull(repository.loadSettings()[FRIEND]?.wealth?.purchases?.get("shot")?.accessLink)
        assertEquals(listOf("$HERO/gun"), store.accessLinks.uses(cannon).map { it.id })
    }

    @Test
    fun linkingAChronicleSheetLeavesItsOtherPurchasesLinked() = storeTest { scope ->
        val hero = WealthFactory.record(sessions = 1)
        val sheet = AccessLink(hero.sessions[0].session, hero)
        val store = scope.linkStore(
            repository(mapOf(HERO to listOf(LinkFactory.purchase("a", sheet), LinkFactory.purchase("b"))))
        )
        store.link("b", HERO, sheet)
        assertTrue(link("a", HERO, store) == sheet && link("b", HERO, store) == sheet)
    }

    @Test
    fun linkingAgainAndUnlinkingChangeOnlyThatPurchase() = storeTest { scope ->
        val store = scope.linkStore(repository(mapOf(HERO to listOf(LinkFactory.purchase("gun", cannon)))))
        store.link("gun", HERO, cannon)
        assertEquals(cannon, link("gun", HERO, store))
        store.unlink("gun", HERO)
        assertNull(link("gun", HERO, store))
        assertTrue(store.accessLinks.uses(cannon).isEmpty())
    }
}
