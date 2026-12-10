package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.LinkFactory.FRIEND
import io.github.scooper4711.chroniclekeeper.record.wealth.LinkFactory.HERO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What the picker offers (R5.10), on `LinkFactory`'s account. The Swift's `AccessLinkStoreTests` change the store,
 * which comes with the storage package (`port-notes.tsv`).
 */
class AccessLinkOptionsTest {
    private fun options(kind: AccessLink.Kind, roster: CharacterRoster = LinkFactory.roster()): AccessLinkOptions {
        val buyer = assertNotNull(roster.characters.firstOrNull { it.id == HERO })
        return AccessLinkOptions(roster, buyer, kind)
    }

    @Test
    fun boonsOfTheSameCampaignAreOfferedTheBuyersFirst() {
        val groups = options(AccessLink.Kind.Boon).groups
        assertEquals(listOf("Sample Hero", "Sample Friend"), groups.map { it.characterName })
        assertEquals(
            listOf(listOf("Sample Alliance Gear"), listOf("#6-00: Sample Boon")),
            groups.map { group -> group.options.map { it.title } }
        )
        assertTrue(groups.all { group -> group.options.all { it.day == null && !it.isTaken } })
    }

    @Test
    fun chronicleSheetsAreTheSameCampaignsSessionsWithTheirDay() {
        val groups = options(AccessLink.Kind.Chronicle).groups
        assertEquals(listOf(HERO, FRIEND), groups.map { it.id })
        val sheet = assertNotNull(groups.firstOrNull()?.options?.firstOrNull())
        assertEquals("#6-04: Sample Scenario 4 (1\u20134)", sheet.title)
        assertEquals(SessionFactory.defaultDate, sheet.day)
        assertEquals("$HERO/1234#1", sheet.link.sourceID)
    }

    @Test
    fun aLinkedBoonIsTakenAndALinkedChronicleSheetIsNot() {
        val buyer = WealthFactory.record(sessions = 1)
        val sheet = AccessLink(buyer.sessions[0].session, buyer)
        val roster = LinkFactory.roster(
            mapOf(
                FRIEND to listOf(
                    LinkFactory.purchase("shot", linkedTo = AccessLink(LinkFactory.cannon)),
                    LinkFactory.purchase("map", linkedTo = sheet)
                )
            )
        )
        val boon = assertNotNull(options(AccessLink.Kind.Boon, roster).groups.lastOrNull()?.options?.firstOrNull())
        assertTrue(boon.isTaken && boon.uses.summary == "shot (Sample Friend)")
        assertEquals(
            "#6-00: Sample Boon is linked to shot (Sample Friend). A boon covers one purchase. Move it to gun?",
            boon.moveQuestion(LinkFactory.purchase("gun"))
        )
        val chronicle = assertNotNull(
            options(AccessLink.Kind.Chronicle, roster).groups.firstOrNull()?.options?.firstOrNull()
        )
        assertTrue(!chronicle.isTaken && chronicle.uses.size == 1)
    }

    @Test
    fun aKindThisVersionDoesNotKnowOffersNothingAndIsNeverTaken() {
        val kind = AccessLink.Kind("achievement")
        val link = AccessLink(kind, "a1", "Sample Master", "Sample Hero")
        val roster = LinkFactory.roster(
            mapOf(
                HERO to listOf(LinkFactory.purchase("a", linkedTo = link), LinkFactory.purchase("b", linkedTo = link))
            )
        )
        assertTrue(options(kind, roster).groups.isEmpty())
        val index = AccessLinkIndex(roster.characters)
        assertEquals(2, index.uses(link).size)
        assertTrue(index.conflictNote(index.uses(link)[0]).isEmpty())
    }

    @Test
    fun searchingKeepsACharactersWholeGroupOrTheTitlesThatMatch() {
        val options = options(AccessLink.Kind.Boon)
        assertEquals(2, options.groups(matching = " ").size)
        assertEquals(listOf("Sample Friend"), options.groups(matching = "friend").map { it.characterName })
        assertEquals(
            listOf("Sample Alliance Gear"),
            options.groups(matching = "GEAR").flatMap { it.options }.map { it.title }
        )
        assertTrue(options.groups(matching = "nothing").isEmpty())
    }

    @Test
    fun aStarfinderBuyerIsOfferedOnlyHisOwnCampaign() {
        val roster = LinkFactory.roster()
        val pilot = assertNotNull(roster.characters.firstOrNull { it.id == LinkFactory.PILOT })
        val groups = AccessLinkOptions(roster, pilot, AccessLink.Kind.Boon).groups
        assertEquals(listOf("Sample Pilot"), groups.map { it.characterName })
        assertNull(groups.firstOrNull()?.options?.firstOrNull()?.day)
    }
}
