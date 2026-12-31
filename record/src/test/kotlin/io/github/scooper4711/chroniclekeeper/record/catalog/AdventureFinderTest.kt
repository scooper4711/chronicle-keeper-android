package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.AdventureKind
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.parsing.SummaryPageParser
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The tests of the Swift `RosterAndFinderTests` that wait for the catalog and the finder, in Swift's order. */
class AdventureFinderTest {
    private fun roster(settings: Map<String, CharacterSettings> = emptyMap()): CharacterRoster {
        val summaries = SummaryPageParser.characters(Fixture.text("summary"))
        val sessions = Fixture.sessionsPage1().sessions + Fixture.sessionsPage2().sessions
        return CharacterRoster(summaries, sessions, settings)
    }

    private fun character(number: String, roster: CharacterRoster): CharacterRecord =
        assertNotNull(roster.characters.firstOrNull { it.summary.number == number })

    @Test
    fun catalogHasOneEntryPerAdventure() {
        val sessions = Fixture.sessionsPage1().sessions + Fixture.sessionsPage2().sessions
        val catalog = AdventureCatalog(sessions)
        assertEquals(catalog.entries.size, catalog.entries.map { it.id }.toSet().size)
        assertEquals(1, catalog.search("6-04").size)
        assertTrue(catalog.search("", Campaign.Starfinder2).all { it.campaign == Campaign.Starfinder2 })
    }

    @Test
    fun finderPutsCharactersWhoPlayedItLast() {
        val roster = roster()
        val catalog = AdventureCatalog(roster.characters.flatMap { record -> record.sessions.map { it.session } })
        val adventure = assertNotNull(catalog.search("6-04").firstOrNull())
        val candidates = AdventureFinder.candidates(adventure, roster)
        assertEquals(roster.characters(Campaign.Pathfinder2).size, candidates.size)
        assertIs<Eligibility.AlreadyPlayed>(candidates.last().eligibility)
    }

    @Test
    fun finderChecksTheLevelRange() {
        val record = character("123456-2002", roster())
        val reference = AdventureReference(
            productID = "new", title = "#9-01: Untouched",
            summary = "A Pathfinder Society Scenario designed for 1st- through 4th-level characters"
        )
        val adventure = AdventureEntry(reference, Campaign.Pathfinder2)
        val range = LevelRange(1, 4)
        assertEquals(Eligibility.OutsideLevels(6, range), AdventureFinder.eligibility(record, adventure))
    }

    /** Repeatable lets a player replay with another character, never with the one who has it (R2.12, #65). */
    @Test
    fun aRepeatableAdventureTheCharacterHasCountsAsPlayed() {
        val roster = roster()
        val bountySession = assertNotNull(
            roster.characters.flatMap { it.sessions }.firstOrNull { it.kind == AdventureKind.Bounty }
        )
        val adventure = AdventureEntry(bountySession.session.adventure, Campaign.Pathfinder2).copy(isRepeatable = true)
        val player = assertNotNull(roster.characters.firstOrNull { bountySession in it.sessions })
        assertEquals(Eligibility.AlreadyPlayed(bountySession.date), AdventureFinder.eligibility(player, adventure))
    }

    private fun published(
        title: String,
        campaign: Campaign = Campaign.Pathfinder2,
        isRepeatable: Boolean = false
    ): AdventureEntry = AdventureEntry.published(
        PublishedAdventure(campaign, title, levelRange = LevelRange(1, 4), isRepeatable = isRepeatable)
    )

    @Test
    fun aPublishedAdventureStandsForTheSessionsThatPlayedIt() {
        val sessions = listOf(
            SessionFactory.session(title = "PFS(2ed) #6-04: Sample Scenario 4 - [Some Con]"),
            SessionFactory.session(title = "Intro: Year of Sample Influence", summary = ""),
            SessionFactory.session(title = "A Homemade Adventure", summary = "")
        )
        val found = listOf(
            published("#6-04: Sample Scenario 4"), published("#6-01: Intro: Year of Sample Influence"),
            published("#8-01: Never Played")
        )
        val merged = AdventureCatalog.merged(found, AdventureCatalog(sessions).entries)
        assertEquals(
            listOf(
                "#6-01: Intro: Year of Sample Influence", "#6-04: Sample Scenario 4", "#8-01: Never Played",
                "A Homemade Adventure"
            ),
            merged.map { it.title }
        )
        assertEquals(merged.size, merged.map { it.id }.toSet().size)
    }

    @Test
    fun listsCampaignsInTheSidebarsOrderAndTitlesByNumber() {
        val merged = AdventureCatalog.merged(
            published = listOf(
                published("#1-01: Starfinder", Campaign.Starfinder2), published("#6-10: Ten"),
                published("#6-04: Four"), published("#6-04: Four Again")
            ),
            own = emptyList()
        )
        assertEquals(listOf("#6-04: Four", "#6-10: Ten", "#1-01: Starfinder"), merged.map { it.title })
    }

    /** paizo.com's own forms, side by side on one Sessions tab: long titles, and a campaign's code in front. */
    @Test
    fun listsAdventuresByTheirNumbersHoweverPaizoWritesThem() {
        val starfinder = listOf(
            "SFS2 #2-01: The First Cut", "SFS2 #1-15: Ruins of the World Soul",
            "Starfinder Society Scenario #1-10: Rites of Rekindling", "SFS2 #1-03: Disaster at Dreamlink Labs",
            "Starfinder Society Scenario #1-09: Abduction"
        ).map {
            SessionFactory.session(title = it, summary = "", points = SessionPoints(4.0, 0.0, Campaign.Starfinder2))
        }
        val pathfinder = listOf(
            "A Homemade Adventure", "Pathfinder Bounty #10: Ten", "PFS(2ed) #6-04: An Enkindled Carnival",
            "Pathfinder Bounty #9: Nine", "#1-03: Escaping the Grave"
        ).map { SessionFactory.session(title = it, summary = "") }
        assertEquals(
            listOf(
                "#1-03: Escaping the Grave", "PFS(2ed) #6-04: An Enkindled Carnival", "A Homemade Adventure",
                "Pathfinder Bounty #9: Nine", "Pathfinder Bounty #10: Ten",
                "SFS2 #1-03: Disaster at Dreamlink Labs", "#1-09: Abduction", "#1-10: Rites of Rekindling",
                "SFS2 #1-15: Ruins of the World Soul", "SFS2 #2-01: The First Cut"
            ),
            AdventureCatalog(starfinder + pathfinder).entries.map { it.shownTitle }
        )
    }

    @Test
    fun listsAdventuresByTheTitlesItShows() {
        val sessions = listOf(
            "#1-20: Magic Unleashed", "Starfinder Society Scenario #1-10: Rites of Rekindling",
            "#1-15: Ruins of the World Soul", "Starfinder Society Scenario #1-2: Mystery of the Frozen Moon"
        ).map { SessionFactory.session(title = it, summary = "") }
        assertEquals(
            listOf(
                "#1-2: Mystery of the Frozen Moon", "#1-10: Rites of Rekindling", "#1-15: Ruins of the World Soul",
                "#1-20: Magic Unleashed"
            ),
            AdventureCatalog(sessions).entries.map { it.shownTitle }
        )
    }

    @Test
    fun aRostersCatalogHoldsItsSessionsAdventures() {
        val catalog = AdventureCatalog(roster())
        assertEquals(1, catalog.search("6-04").size)
        assertTrue(catalog.search("1-0", Campaign.Pathfinder1).isEmpty())
        assertTrue(catalog.entries.all { it.coverArt == null })
    }

    @Test
    fun aPublishedAdventureIsPlayedByItsCodeOrItsName() {
        val numbered = SessionFactory.session(title = "PFS(2ed) #6-04: Sample Scenario 4")
        val intro = SessionFactory.session(title = "Intro: Year of Sample Influence")
        assertTrue(published("#6-04: Sample Scenario 4").matches(numbered))
        assertTrue(!published("#6-05: Another").matches(numbered))
        assertTrue(published("#6-01: Intro: Year of Sample Influence").matches(intro))
        assertTrue(!published("#5-01: Intro: Year of Sample Wonder").matches(intro))
        assertTrue(!published("#6-01: Intro: Year of Sample Influence", Campaign.Starfinder2).matches(intro))
    }

    /** Repeatable or not, a published adventure the character has counts as played (R2.12, #65). */
    @Test
    fun aPublishedAdventureTheCharacterPlayedCountsAsPlayed() {
        val roster = roster()
        val record = assertNotNull(
            roster.characters.firstOrNull { record ->
                record.sessions.any { AdventureClassifier.code(it.session.adventure) == "6-04" }
            }
        )
        for (isRepeatable in listOf(false, true)) {
            val adventure = published("#6-04: Sample Scenario 4", isRepeatable = isRepeatable)
            assertIs<Eligibility.AlreadyPlayed>(
                AdventureFinder.eligibility(record, adventure), "isRepeatable = $isRepeatable"
            )
        }
    }
}
