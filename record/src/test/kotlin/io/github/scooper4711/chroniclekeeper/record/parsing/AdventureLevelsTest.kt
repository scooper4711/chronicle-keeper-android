package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.AdventureRow
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.adventures.LevelTable
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.catalog.adventureEntry
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A session's levels: paizo.com's description first, then the table (#152). From the Swift's `LevelTableTests`. */
class AdventureLevelsTest {
    @Serializable
    private class Cases(val table: List<AdventureRow>, val sessions: List<Case>)

    @Serializable
    private class Case(
        val why: String,
        val title: String,
        val campaign: String,
        val summary: String,
        val lowest: Int? = null,
        val highest: Int? = null
    )

    /** The cases both apps' rules must pass, written by hand in the Apple app's repository. */
    @Test
    fun adventureLevelsMatchTheVectors() {
        val file = checkNotNull(javaClass.getResource("/adventures/adventure-levels.json"))
        val cases = Json.decodeFromString(Cases.serializer(), file.readText())
        val table = LevelTable(cases.table)
        assertTrue(cases.sessions.isNotEmpty())
        for (case in cases.sessions) {
            val adventure = AdventureReference(productID = "", title = case.title, summary = case.summary)
            val levels = AdventureLevels.range(adventure, Campaign(case.campaign), table)
            assertEquals(case.lowest to case.highest, levels?.lowest to levels?.highest, case.why)
        }
    }

    private fun session(title: String, summary: String = "", campaign: Campaign = Campaign.Starfinder2): PlayedSession =
        SessionFactory.session(
            title = title, summary = summary,
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 0.0, campaign = campaign)
        )

    private fun progress(session: PlayedSession): SessionProgress =
        ProgressCalculator(session.campaign).history(listOf(session), CharacterSettings()).single()

    /** The adventure the ticket is about: paizo.com gives it no description. */
    @Test
    fun aSessionWithoutADescriptionGetsTheShippedLevels() {
        val played = session(RUINS)
        val progress = progress(played)
        assertEquals(LevelRange(3, 4), progress.levels)
        assertEquals("$RUINS (3\u20134)", progress.titleWithLevels)
        assertEquals(LevelRange(3, 4), played.adventureEntry.levelRange)
        assertEquals(listOf(3), progress.offeredPregenLevels)
    }

    @Test
    fun paizosDescriptionWins() {
        val summary = "A Starfinder Society Scenario designed for 5th- through 6th-level characters"
        assertEquals(LevelRange(5, 6), progress(session(RUINS, summary)).levels)
    }

    @Test
    fun anotherCampaignsSessionHasNoShippedLevels() {
        assertNull(progress(session("#1-15: Ruins of the World Soul", campaign = Campaign.Other("ACG"))).levels)
    }

    /** Played at 1st level, the scenario for levels 3 and 4 waits, as it would with a description (R2.6). */
    @Test
    fun aChronicleBelowTheShippedLevelsIsHeld() {
        val progress = progress(session(RUINS))
        assertTrue(progress.wasHeld && progress.waitsForLevel == 3)
    }

    private companion object {
        const val RUINS = "SFS2 #1-15: Ruins of the World Soul"
    }
}
