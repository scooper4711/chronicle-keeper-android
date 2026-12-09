package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Which reported session an unreported sheet belongs to (R1.15). */
class PendingSheetMatcherTest {
    private fun matcher(
        sheets: Map<String, SheetReading>,
        sessions: List<PlayedSession>,
        hasSheet: (String, PlayedSession) -> Boolean = { _, _ -> false }
    ): PendingSheetMatcher {
        val roster = UnreportedFactory.roster(sheets, sessions)
        return PendingSheetMatcher(roster.characters, hasSheet)
    }

    private fun session(
        code: String,
        number: Int,
        eventCode: String = "1234",
        date: Instant? = null
    ): PlayedSession = SessionFactory.session(
        title = if (code.startsWith("Bounty")) "Pathfinder $code: Sample Hound" else "#$code: Sample Adventure",
        date = date ?: Instant.ofEpochSecond(1_780_000_000), sessionNumber = number, eventCode = eventCode
    )

    private fun friendsSession(title: String, eventCode: String): PlayedSession =
        UnreportedFactory.friendsSession(title, eventCode)

    /** A character plays an adventure once for credit, so the dates say nothing. */
    @Test
    fun aSheetGoesToItsCharactersSessionOfTheSameNumberWhateverTheDates() {
        val yearsAgo = session("6-05", number = 3, date = Instant.ofEpochSecond(1_600_000_000))
        val matcher = matcher(mapOf("a" to UnreportedFactory.reading()), listOf(yearsAgo))
        val match = assertNotNull(matcher.adoptions.firstOrNull())
        assertEquals(1, matcher.adoptions.size)
        assertEquals("unreported/a", match.sheet.id)
        assertEquals(yearsAgo, match.session)
        assertEquals(UnreportedFactory.HERO, match.from)
        assertEquals(UnreportedFactory.HERO, match.to)
        assertTrue(matcher.elsewhere.isEmpty())
    }

    @Test
    fun aSheetNeverMatchesAnotherScenarioNumber() {
        val matcher = matcher(mapOf("a" to UnreportedFactory.reading()), listOf(session("6-04", number = 1)))
        assertTrue(matcher.adoptions.isEmpty())
        assertTrue(matcher.elsewhere.isEmpty())
    }

    @Test
    fun aSheetWithoutANumberMatchesNothing() {
        val matcher = matcher(
            mapOf("a" to UnreportedFactory.reading(code = null)), listOf(session("6-05", number = 1))
        )
        assertTrue(matcher.adoptions.isEmpty())
    }

    /** A convention day: four sheets, and the GMs report in any order. */
    @Test
    fun eachSheetOfAConventionDayLandsOnItsOwnSession() {
        val codes = listOf("6-01", "6-02", "6-03", "6-05")
        val sheets = codes.associateWith { UnreportedFactory.reading(code = it) }
        val reported = listOf(codes[2], codes[0], codes[3], codes[1]).mapIndexed { index, code ->
            session(code, number = index + 1)
        }
        val matcher = matcher(sheets, reported)
        assertEquals(4, matcher.adoptions.size)
        for (match in matcher.adoptions) {
            assertEquals(
                "unreported/" + (AdventureClassifier.code(match.session.adventure) ?: ""), match.sheet.id
            )
        }
    }

    @Test
    fun aSessionThatHasASheetKeepsIt() {
        val reported = session("6-05", number = 1)
        val matcher = matcher(mapOf("a" to UnreportedFactory.reading()), listOf(reported)) { number, session ->
            number == UnreportedFactory.HERO && session == reported
        }
        assertTrue(matcher.adoptions.isEmpty())
    }

    /**
     * Two sheets of one adventure: the one whose event code a session has takes that session, and each session
     * takes one sheet.
     */
    @Test
    fun twoSheetsOfOneAdventureTakeTheSessionWithTheirEventCodeOrElseTheOldest() {
        val sheets = mapOf(
            "first" to UnreportedFactory.reading(code = "Bounty 19", eventCode = "777"),
            "second" to UnreportedFactory.reading(code = "Bounty 19") { it.copy(playedOn = "2026-06-02") }
        )
        val older = session("Bounty #19", number = 1, eventCode = "555", date = Instant.ofEpochSecond(1_780_000_000))
        val newer = session("Bounty #19", number = 2, eventCode = "777", date = Instant.ofEpochSecond(1_780_090_000))
        val matcher = matcher(sheets, listOf(newer, older))
        val first = assertNotNull(matcher.adoptions.firstOrNull { it.sheet.id == "unreported/first" })
        val second = assertNotNull(matcher.adoptions.firstOrNull { it.sheet.id == "unreported/second" })
        assertEquals(newer, first.session)
        assertEquals(older, second.session)
    }

    @Test
    fun aSecondSheetOfAnAdventureWithOneSessionKeepsWaiting() {
        val sheets = mapOf(
            "first" to UnreportedFactory.reading(),
            "second" to UnreportedFactory.reading { it.copy(playedOn = "2026-06-02") }
        )
        val matcher = matcher(sheets, listOf(session("6-05", number = 1)))
        assertEquals(listOf("unreported/first"), matcher.adoptions.map { it.sheet.id })
    }

    // MARK: - Another character

    @Test
    fun aSessionOfAnotherCharacterWithTheNumberAndTheEventCodeIsOfferedNotTaken() {
        val friends = friendsSession("#6-05: Sample Ashes", "9999")
        val matcher = matcher(mapOf("a" to UnreportedFactory.reading(eventCode = "9999")), listOf(friends))
        val match = assertNotNull(matcher.elsewhere.firstOrNull())
        assertTrue(matcher.adoptions.isEmpty())
        assertEquals(UnreportedFactory.HERO, match.from)
        assertEquals(UnreportedFactory.FRIEND, match.to)
        assertEquals(friends, match.session)
        assertEquals("elsewhere:123456-2002/9999#2", match.id)
    }

    @Test
    fun anotherCharactersSessionNeedsTheEventCodeToo() {
        val friends = friendsSession("#6-05: Sample Ashes", "9999")
        assertTrue(matcher(mapOf("a" to UnreportedFactory.reading()), listOf(friends)).elsewhere.isEmpty())
        val other = UnreportedFactory.reading(eventCode = "1111")
        assertTrue(matcher(mapOf("a" to other), listOf(friends)).elsewhere.isEmpty())
    }

    @Test
    fun anotherCharactersSessionThatHasASheetIsNotOffered() {
        val friends = friendsSession("#6-05: Sample Ashes", "9999")
        val matcher = matcher(mapOf("a" to UnreportedFactory.reading(eventCode = "9999")), listOf(friends)) { _, _ ->
            true
        }
        assertTrue(matcher.elsewhere.isEmpty())
    }

    @Test
    fun aCharacterOfAnotherCampaignIsNeverOffered() {
        val starfinder = SessionFactory.session(
            title = "#6-05: Sample Elsewhere",
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 0.0, campaign = Campaign.Starfinder2),
            sessionNumber = 2, eventCode = "9999", characterName = "Sample Robot", playerNumber = "123456-701"
        )
        val roster = CharacterRoster(
            listOf(
                UnreportedFactory.summary(),
                UnreportedFactory.summary("123456-701", name = "Sample Robot", campaign = Campaign.Starfinder2)
            ),
            listOf(starfinder),
            mapOf(
                UnreportedFactory.HERO to UnreportedFactory.settings(
                    mapOf("a" to UnreportedFactory.reading(eventCode = "9999"))
                )
            )
        )
        assertTrue(PendingSheetMatcher(roster.characters) { _, _ -> false }.elsewhere.isEmpty())
    }

    @Test
    fun aSheetWithASessionOfItsOwnIsNotOfferedElsewhere() {
        val own = session("6-05", number = 1, eventCode = "9999")
        val friends = friendsSession("#6-05: Sample Adventure", "9999")
        val matcher = matcher(mapOf("a" to UnreportedFactory.reading(eventCode = "9999")), listOf(own, friends))
        assertEquals(listOf(own), matcher.adoptions.map { it.session })
        assertTrue(matcher.elsewhere.isEmpty())
    }

    // MARK: - Added for the port

    /** No event code is typed on Android, so a waiting sheet takes the oldest session of its adventure. */
    @Test
    fun aSheetWithNoEventCodeTakesTheOldestSessionOfItsAdventure() {
        val older = session("6-05", number = 1, eventCode = "555", date = Instant.ofEpochSecond(1_780_000_000))
        val newer = session("6-05", number = 2, eventCode = "777", date = Instant.ofEpochSecond(1_780_090_000))
        val matcher = matcher(mapOf("a" to UnreportedFactory.reading()), listOf(newer, older))
        assertEquals(listOf(older), matcher.adoptions.map { it.session })
    }

    @Test
    fun twoUndatedSheetsOfOneDayTakeTheirSessionsInTheOrderOfTheirIds() {
        val sheets = mapOf(
            "b" to UnreportedFactory.reading(code = "6-05"),
            "a" to UnreportedFactory.reading(code = "6-05")
        )
        val first = session("6-05", number = 1, eventCode = "555")
        val second = session("6-05", number = 2, eventCode = "777", date = Instant.ofEpochSecond(1_780_090_000))
        val matcher = matcher(sheets, listOf(second, first))
        assertEquals(listOf("unreported/a", "unreported/b"), matcher.adoptions.map { it.sheet.id }.sorted())
    }
}
