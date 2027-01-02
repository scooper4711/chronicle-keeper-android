package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.AdventureTitle
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Starfinder Society's first season is titled in full on paizo.com; the app shows it like every other. */
class ShownTitleTest {
    @Test
    fun showsTheShortForm() {
        val titles = listOf(
            "Starfinder Society Scenario #1-10: Rites of Rekindling" to "#1-10: Rites of Rekindling",
            "Starfinder Society Special #6-99: A Made-Up Finale" to "Special #6-99: A Made-Up Finale",
            "#6-03: Godsrain in a Godless Land" to "#6-03: Godsrain in a Godless Land",
            "Starfinder Society Roleplaying Guild Guide" to "Starfinder Society Roleplaying Guild Guide",
            "Starfinder Free RPG Day" to "Starfinder Free RPG Day",
        )
        for ((title, shown) in titles) assertEquals(shown, AdventureTitle.shown(title), title)
    }

    @Test
    fun keepsPaizosTitleAndShowsTheShortOneWithLevels() {
        val adventure = AdventureReference(
            productID = "",
            title = "Starfinder Society Scenario #1-10: Rites of Rekindling",
            summary = "A Starfinder Society Scenario designed for 1st- through 2nd-level characters",
        )
        assertEquals("Starfinder Society Scenario #1-10: Rites of Rekindling", adventure.title)
        val session = SessionFactory.session(title = adventure.title, summary = adventure.summary)
        val progress = ProgressCalculator(Campaign.Starfinder2).progress(session, CharacterSettings())
        assertTrue(progress.titleWithLevels.startsWith("#1-10: Rites of Rekindling"))
    }
}
