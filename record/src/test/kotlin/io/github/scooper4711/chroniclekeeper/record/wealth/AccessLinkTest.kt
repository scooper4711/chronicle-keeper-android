package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccessLinkTest {
    private val cannon = boon("Sample Boon", of = "Sample Hero", reward = "r1")
    private val boonLink = AccessLink(cannon)

    private fun boon(name: String, of: String, reward: String): Boon = Boon(
        BoonFields(
            characterName = of,
            name = name,
            downloadURL = "https://example.com/boon?character=${of.length}&reward=$reward"
        )
    )

    private fun wealthJson(link: AccessLink): String =
        SavedFormat.json.encodeToString(CharacterWealth.serializer(), CharacterWealth().add(linked(link)))

    private fun linked(link: AccessLink): Purchase = WealthFactory.purchase("x", price = 5).copy(accessLink = link)

    @Test
    fun aBoonLinkCopiesTheBoonsIDAndNames() {
        assertTrue(boonLink.kind == AccessLink.Kind.Boon && boonLink.sourceID == cannon.id)
        assertEquals("Sample Hero's boon Sample Boon", boonLink.sourceDescription)
    }

    @Test
    fun aChronicleLinkNamesTheSessionByItsCharactersNumber() {
        val record = WealthFactory.record(sessions = 1)
        val link = AccessLink(record.sessions[0].session, record)
        assertTrue(link.kind == AccessLink.Kind.Chronicle && link.sourceID == "123456-2001/1234#1")
        assertEquals("Sample Hero's Chronicle Sheet for #6-01: Scenario 1", link.sourceDescription)
        assertNotEquals(link.key, AccessLink(AccessLink.Kind.Boon, link.sourceID, "", "").key)
    }

    @Test
    fun theKnownKindsNameThemselves() {
        val record = WealthFactory.record(sessions = 1)
        val sheet = AccessLink(record.sessions[0].session, record)
        assertTrue(boonLink.linkedLabel == "Linked to a boon" && boonLink.unlinkTitle == "Unlink Boon")
        assertTrue(
            sheet.linkedLabel == "Linked to a Chronicle Sheet" && sheet.unlinkTitle == "Unlink Chronicle Sheet"
        )
        assertEquals("\"boon\"", SavedFormat.json.encodeToString(AccessLink.Kind.serializer(), AccessLink.Kind.Boon))
    }

    @Test
    fun aLinkOfAKindANewerVersionAddedIsReadAndKept() {
        val json = """
            {"purchases":{"x":{"id":"x","name":"Sample Cannon","unitPrice":5,"accessLink":{"kind":"achievement",
            "sourceID":"a1","sourceName":"Sample Master","characterName":"Sample Hero"}}}}
        """.trimIndent()
        val wealth = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), json)
        val link = assertNotNull(wealth.purchases["x"]?.accessLink)
        assertTrue(link.kind == AccessLink.Kind("achievement") && link.kind != AccessLink.Kind.Boon)
        assertEquals("Sample Hero's Sample Master", link.sourceDescription)
        assertTrue(link.linkedLabel == "Linked" && link.unlinkTitle == "Unlink")
        val saved = SavedFormat.json.encodeToString(CharacterWealth.serializer(), wealth)
        assertTrue("\"kind\": \"achievement\"" in saved)
        assertEquals(wealth, SavedFormat.json.decodeFromString(CharacterWealth.serializer(), saved))
    }

    @Test
    fun aPurchaseSavedWithoutALinkHasNone() {
        val saved = SavedFormat.json.encodeToString(Purchase.serializer(), WealthFactory.purchase("rope", price = 1))
        assertFalse("accessLink" in saved)
        assertNull(SavedFormat.json.decodeFromString(Purchase.serializer(), saved).accessLink)
    }

    @Test
    fun sellingKeepsTheLinkAndUnlinkingRemovesIt() {
        var wealth = CharacterWealth().add(WealthFactory.purchase("cannon", price = 100))
        wealth = wealth.link("cannon", to = boonLink)
        wealth = wealth.sell("cannon", after = "", order = LedgerOrder(emptyList()))
        assertEquals(boonLink, wealth.purchases["cannon"]?.accessLink)
        wealth = wealth.unlink("cannon")
        assertNull(wealth.purchases["cannon"]?.accessLink)
    }

    @Test
    fun aKindIsSavedAsItsPlainText() {
        assertEquals("\"boon\"", SavedFormat.json.encodeToString(AccessLink.Kind.serializer(), AccessLink.Kind.Boon))
    }

    @Test
    fun aPurchaseKeepsItsLinkThroughASave() {
        val purchase = linked(boonLink)
        val saved = SavedFormat.json.encodeToString(Purchase.serializer(), purchase)
        assertEquals(purchase, SavedFormat.json.decodeFromString(Purchase.serializer(), saved))
        assertEquals("c1/r1", AccessLink.chronicleID(characterNumber = "c1", sessionKey = "r1"))
    }

    @Test
    fun aChronicleLinkHasItsOwnKeyAndTexts() {
        val sheet = AccessLink(AccessLink.Kind.Chronicle, "123456-2001/1234#1", "Sample Scenario #1-01", "A. Player")
        assertEquals("A. Player's Chronicle Sheet for Sample Scenario #1-01", sheet.sourceDescription)
        assertEquals("Linked to a Chronicle Sheet", sheet.linkedLabel)
        assertEquals("Unlink Chronicle Sheet", sheet.unlinkTitle)
        assertEquals("Linked to a boon", boonLink.linkedLabel)
        assertEquals("Unlink Boon", boonLink.unlinkTitle)
        assertNotEquals(boonLink.key, AccessLink(AccessLink.Kind.Chronicle, boonLink.sourceID, "", "").key)
        assertEquals("chronicle:123456-2001/1234#1", sheet.key)
    }

    @Test
    fun theLinkOfAPurchaseShowsInTheLedgersFile() {
        assertTrue("\"sourceID\": \"${cannon.id}\"" in wealthJson(boonLink))
    }
}
