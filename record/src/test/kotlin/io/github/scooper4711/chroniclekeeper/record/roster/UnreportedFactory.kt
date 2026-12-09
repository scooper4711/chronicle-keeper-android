package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import java.time.Instant

/**
 * Chronicle sheets added ahead of their report, for the tests of R1.14 and R1.15: Sample Hero (2001), who has the
 * default session of #6-04, and Sample Friend (2002).
 */
object UnreportedFactory {
    const val HERO = "123456-2001"
    const val FRIEND = "123456-2002"

    /** What a sheet of #6-05, played after the default session, is taken to say; `change` adjusts it. */
    fun reading(
        code: String? = "6-05",
        eventCode: String? = null,
        change: (SheetReading) -> SheetReading = { it }
    ): SheetReading = change(
        SheetReading(
            code = code, eventCode = eventCode, xp = 4.0, funds = 1_400, playedOn = "2026-06-01",
            addedAt = Instant.ofEpochSecond(1_780_400_000)
        )
    )

    fun summary(
        number: String = HERO,
        name: String = "Sample Hero",
        campaign: Campaign = Campaign.Pathfinder2
    ): CharacterSummary = CharacterSummary(number, campaign, name, emptyList(), emptyList())

    val characters: List<CharacterSummary> = listOf(summary(), summary(FRIEND, name = "Sample Friend"))

    /** Settings holding these sheets, by sheet ID. */
    fun settings(sheets: Map<String, SheetReading>): CharacterSettings = CharacterSettings(
        wealth = CharacterWealth(sheetReadings = sheets.mapKeys { UnreportedSheet.key(it.key) })
    )

    /** Both characters, with the hero's sheets and the sessions paizo.com lists. */
    fun roster(
        sheets: Map<String, SheetReading>,
        sessions: List<PlayedSession> = listOf(SessionFactory.session())
    ): CharacterRoster = CharacterRoster(characters, sessions, mapOf(HERO to settings(sheets)))

    /** A session paizo.com lists for the friend. */
    fun friendsSession(title: String, eventCode: String, sessionNumber: Int = 2): PlayedSession =
        SessionFactory.session(
            title = title, sessionNumber = sessionNumber, eventCode = eventCode, characterName = "Sample Friend",
            playerNumber = FRIEND
        )
}
