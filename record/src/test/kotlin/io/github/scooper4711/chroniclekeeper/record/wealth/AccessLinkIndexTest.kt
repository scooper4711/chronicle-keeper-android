package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.LinkFactory.FRIEND
import io.github.scooper4711.chroniclekeeper.record.wealth.LinkFactory.HERO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AccessLinkIndexTest {
    private val cannon = AccessLink(LinkFactory.cannon)

    private fun use(id: String, number: String, roster: CharacterRoster): AccessLinkUse {
        val record = assertNotNull(roster.characters.firstOrNull { it.id == number })
        val purchase = assertNotNull(record.settings.wealth.purchases[id])
        return AccessLinkUse(number, record.name, purchase)
    }

    @Test
    fun itFindsABoonsPurchaseOnAnyCharacter() {
        val roster = LinkFactory.roster(mapOf(HERO to listOf(LinkFactory.purchase("gun", linkedTo = cannon))))
        val index = AccessLinkIndex(roster.characters)
        val uses = index.uses(cannon)
        assertEquals(listOf("$HERO/gun"), uses.map { it.id })
        assertEquals("gun (Sample Hero)", uses.summary)
        assertTrue(index.uses(AccessLink(LinkFactory.gear)).isEmpty())
    }

    @Test
    fun aBoonLinkedTwiceSaysSoOnBothPurchases() {
        val roster = LinkFactory.roster(
            mapOf(
                HERO to listOf(LinkFactory.purchase("gun", linkedTo = cannon)),
                FRIEND to listOf(LinkFactory.purchase("shot", linkedTo = cannon))
            )
        )
        val index = AccessLinkIndex(roster.characters)
        assertEquals(
            "This boon is also linked to shot (Sample Friend). A boon covers one purchase, so unlink one of them.",
            index.conflictNote(use("gun", HERO, roster))
        )
        assertTrue("gun (Sample" in index.conflictNote(use("shot", FRIEND, roster)))
    }

    @Test
    fun aBoonLinkedOnceAndASharedChronicleSheetHaveNoNote() {
        val buyer = WealthFactory.record(sessions = 1)
        val sheet = AccessLink(buyer.sessions[0].session, buyer)
        val roster = LinkFactory.roster(
            mapOf(
                HERO to listOf(
                    LinkFactory.purchase("gun", linkedTo = cannon), LinkFactory.purchase("a", linkedTo = sheet),
                    LinkFactory.purchase("b", linkedTo = sheet), LinkFactory.purchase("plain")
                )
            )
        )
        val index = AccessLinkIndex(roster.characters)
        assertEquals(2, index.uses(sheet).size)
        for (id in listOf("gun", "a", "b", "plain")) {
            assertTrue(index.conflictNote(use(id, HERO, roster)).isEmpty(), "for $id")
        }
    }

    @Test
    fun usesComeByCharacterNameThenInTheOrderTheyWereAdded() {
        val roster = LinkFactory.roster(
            mapOf(
                HERO to listOf(
                    LinkFactory.purchase("late", cannon).copy(addedAt = java.time.Instant.ofEpochSecond(9)),
                    LinkFactory.purchase("early", cannon).copy(addedAt = java.time.Instant.ofEpochSecond(2))
                ),
                FRIEND to listOf(LinkFactory.purchase("shot", cannon))
            )
        )
        assertEquals(
            listOf("$FRIEND/shot", "$HERO/early", "$HERO/late"),
            AccessLinkIndex(roster.characters).uses(cannon).map { it.id }
        )
    }
}
