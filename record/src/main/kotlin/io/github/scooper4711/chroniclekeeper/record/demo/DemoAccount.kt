package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import java.time.Instant
import java.util.Locale

/**
 * A fictional account for trying the app without signing in, for App Review, screenshots and UI tests.
 * Every name, number, event and adventure title here is made up.
 */
object DemoAccount {
    const val PLAYER_NUMBER = "123456"

    /** The moment the demo account is read, in whole seconds since the epoch; every demo date counts back from it. */
    internal const val READ_AT_SECONDS = 1_795_000_000L

    internal const val SECONDS_PER_DAY = 86_400L

    /** The demo account as read at `fetchedAt`, which is the demo's fixed reading time unless the caller gives one. */
    fun snapshot(fetchedAt: Instant = Instant.ofEpochSecond(READ_AT_SECONDS)): AccountSnapshot =
        AccountSnapshot(
            characters = characters,
            sessions = sessions,
            boons = DemoBoons.boons,
            fetchedAt = fetchedAt
        )

    internal val characters: List<CharacterSummary> = listOf(
        CharacterSummary(
            number = "$PLAYER_NUMBER-2001", campaign = Campaign.Pathfinder2, name = "Valeria Stonebrook",
            factions = listOf(NamedValue("Envoy's Alliance", 14), NamedValue("Horizon Hunters", 22)),
            standing = listOf(NamedValue("Fame", 41))
        ),
        CharacterSummary(
            number = "$PLAYER_NUMBER-2002", campaign = Campaign.Pathfinder2, name = "Pip Underbough",
            factions = listOf(NamedValue("Grand Archive", 6)), standing = listOf(NamedValue("Fame", 9))
        ),
        CharacterSummary(
            number = "$PLAYER_NUMBER-2003", campaign = Campaign.Pathfinder2, name = "Morrow Ashgrove",
            factions = emptyList(), standing = listOf(NamedValue("Fame", 0))
        ),
        CharacterSummary(
            number = "$PLAYER_NUMBER-2004", campaign = Campaign.Pathfinder2, name = "Zenobia Everbright",
            factions = listOf(
                NamedValue("Envoy's Alliance", 31), NamedValue("Grand Archive", 27),
                NamedValue("Horizon Hunters", 64), NamedValue("Radiant Oath", 18),
                NamedValue("Verdant Wheel", 40), NamedValue("Vigilant Seal", 23)
            ),
            standing = listOf(NamedValue("Fame", 203))
        ),
        CharacterSummary(
            number = "$PLAYER_NUMBER-1301", campaign = Campaign.Pathfinder1, name = "Bartholomew Quillfeather",
            factions = listOf(
                NamedValue("Dark Archive", 12), NamedValue("Grand Lodge", 9),
                NamedValue("Lantern Lodge", 15), NamedValue("Liberty's Edge", 7),
                NamedValue("Scarab Sages", 20), NamedValue("Sczarni", 4),
                NamedValue("Shadow Lodge", 11), NamedValue("Silver Crusade", 18),
                NamedValue("Sovereign Court", 6), NamedValue("The Exchange", 13)
            ),
            standing = listOf(NamedValue("Fame", 115))
        ),
        CharacterSummary(
            number = "$PLAYER_NUMBER-801", campaign = Campaign.Starfinder1, name = "Kessa Brightwater",
            factions = listOf(
                NamedValue("Acquisitives", 10), NamedValue("Dataphiles", 14),
                NamedValue("Exo-Guardians", 8), NamedValue("Second Seekers", 16),
                NamedValue("Wayfinders", 12)
            ),
            standing = listOf(NamedValue("Total Reputation", 60))
        ),
        CharacterSummary(
            number = "$PLAYER_NUMBER-701", campaign = Campaign.Starfinder2, name = "Zix-7",
            factions = emptyList(), standing = emptyList()
        ),
        CharacterSummary(
            number = "$PLAYER_NUMBER-702", campaign = Campaign.Starfinder2, name = "Captain Oreth Vane",
            factions = emptyList(), standing = emptyList()
        )
    )

    internal val sessions: List<PlayedSession>
        get() = valeriaSessions() + pipSessions() + morrowSessions() + starfinderSessions()

    private fun valeriaSessions(): List<PlayedSession> {
        val who = DemoCharacter("$PLAYER_NUMBER-2001", "Valeria Stonebrook")
        val adventures = listOf(
            DemoAdventure.scenario("#6-02: The Lantern Fair", levels = "1st- through 4th"),
            DemoAdventure.scenario("#6-05: Ashes Over Highhelm", levels = "1st- through 4th"),
            DemoAdventure.quest("Pathfinder Quest (Series 2) #15: The Missing Bell"),
            DemoAdventure.scenario("#6-09: Tides of the Glass Sea", levels = "3rd- through 6th"),
            DemoAdventure.bounty("Pathfinder Bounty #21: The Clockwork Hound"),
            DemoAdventure.scenario("#6-12: Beneath the Ninth Arch", levels = "3rd- through 6th"),
            // A Chronicle Paizo's "Applying Credit" rules held until she reached the pregen's level: shown with
            // an asterisk, since level 2 falls outside this adventure's 7th- through 10th-level range.
            DemoAdventure.scenario("#6-20: The Severed Stars", levels = "7th- through 10th")
        )
        return adventures.mapIndexed { index, adventure ->
            adventure.session(who, number = index + 1, daysAgo = 300 - index * 40, campaign = Campaign.Pathfinder2)
        }
    }

    private fun pipSessions(): List<PlayedSession> {
        val who = DemoCharacter("$PLAYER_NUMBER-2002", "Pip Underbough")
        val slow = DemoAdventure.scenario("#6-02: The Lantern Fair", levels = "1st- through 4th", reputation = 2.0)
        val credit = DemoAdventure.scenario("#6-07: A Feast for Crows", levels = "1st- through 4th", isCredit = true)
        // GM credit for an adventure she had already played: a duplicate that doesn't count (R2.12).
        val repeated = DemoAdventure.scenario("#6-02: The Lantern Fair", levels = "1st- through 4th", isCredit = true)
        val player = DemoCharacter(PLAYER_NUMBER, who.name)
        return listOf(
            slow.session(who, number = 7, daysAgo = 120, campaign = Campaign.Pathfinder2),
            credit.session(player, number = 8, daysAgo = 60, campaign = Campaign.Pathfinder2),
            repeated.session(player, number = 12, daysAgo = 20, campaign = Campaign.Pathfinder2)
        )
    }

    /**
     * GM credit for a 3rd- to 6th-level adventure given to her at 1st level and applied at once, as the Guide lets a
     * 1st-level character (R2.13): she reaches level 2 sooner, which releases a Chronicle held for level 2.
     */
    private fun morrowSessions(): List<PlayedSession> {
        val who = DemoCharacter("$PLAYER_NUMBER-2003", "Morrow Ashgrove")
        val player = DemoCharacter(PLAYER_NUMBER, who.name)
        val credit = DemoAdventure.scenario("#6-14: The Gilded Cage", levels = "3rd- through 6th", isCredit = true)
        val waiting = DemoAdventure.scenario("#6-03: Salt and Silence", levels = "2nd- through 5th")
        val first = DemoAdventure.scenario("#6-01: Lanterns in the Fog", levels = "1st- through 4th")
        val second = DemoAdventure.scenario("#6-04: An Enkindled Carnival", levels = "1st- through 4th")
        return listOf(
            credit.session(player, number = 13, daysAgo = 250, campaign = Campaign.Pathfinder2),
            waiting.session(who, number = 14, daysAgo = 200, campaign = Campaign.Pathfinder2),
            first.session(who, number = 15, daysAgo = 150, campaign = Campaign.Pathfinder2),
            second.session(who, number = 16, daysAgo = 100, campaign = Campaign.Pathfinder2)
        )
    }

    private fun starfinderSessions(): List<PlayedSession> {
        val zix = DemoCharacter("$PLAYER_NUMBER-701", "Zix-7")
        val oreth = DemoCharacter("$PLAYER_NUMBER-702", "Captain Oreth Vane")
        val first = DemoAdventure.starfinder("SFS2 #1-03: Static on the Drift")
        val second = DemoAdventure.starfinder("SFS2 #1-06: The Hollow Moon")
        return listOf(
            first.session(zix, number = 9, daysAgo = 200, campaign = Campaign.Starfinder2),
            second.session(zix, number = 10, daysAgo = 30, campaign = Campaign.Starfinder2),
            first.session(oreth, number = 11, daysAgo = 90, campaign = Campaign.Starfinder2)
        )
    }

    /** One made-up adventure, and how a session of it went. */
    private class DemoAdventure(
        val title: String,
        val summary: String,
        val achievementPoints: Double,
        val reputation: Double?,
        val isCredit: Boolean = false
    ) {
        /** Stable across launches, and the same for every session of this adventure. */
        val productID: String
            get() = "demo-" + title.lowercase(Locale.ROOT).filter { it.isLetter() || it.isDigit() }.take(24)

        // Four arguments, as the Swift has them: the character, the event's number, the days ago and the campaign.
        fun session(character: DemoCharacter, number: Int, daysAgo: Int, campaign: Campaign): PlayedSession {
            val fields = PlayedSessionFields(
                date = Instant.ofEpochSecond(READ_AT_SECONDS - daysAgo * SECONDS_PER_DAY),
                gameMaster = if (isCredit) "Demo Player" else "Imaginary GM",
                adventure = AdventureReference(productID = productID, title = title, summary = summary),
                points = SessionPoints(
                    achievementPoints = achievementPoints,
                    gmCredits = if (isCredit) 1.0 else 0.0,
                    campaign = campaign
                ),
                eventCode = "900$number",
                eventName = "Demo Game Day",
                sessionNumber = number,
                playerNumber = character.number,
                characterName = character.name,
                reputation = reputation,
                isGameMaster = isCredit
            )
            return PlayedSession(fields)
        }

        companion object {
            // Three arguments, as the Swift has them: the title, the levels and the reputation or credit flag.
            fun scenario(
                title: String,
                levels: String,
                reputation: Double = 4.0,
                isCredit: Boolean = false
            ): DemoAdventure = DemoAdventure(
                title = title,
                summary = "A Pathfinder Society Scenario designed for $levels-level characters",
                achievementPoints = 4.0,
                reputation = reputation,
                isCredit = isCredit
            )

            fun quest(title: String): DemoAdventure = DemoAdventure(
                title = title,
                summary = "A Pathfinder Society Quest designed for 1st- through 4th-level characters",
                achievementPoints = 2.0,
                reputation = 2.0
            )

            fun bounty(title: String): DemoAdventure = DemoAdventure(
                title = title,
                summary = "A Pathfinder Bounty designed for 1st-level characters",
                achievementPoints = 2.0,
                reputation = 1.0
            )

            fun starfinder(title: String): DemoAdventure = DemoAdventure(
                title = title,
                summary = "A Starfinder Society Scenario designed for 1st- through 4th-level characters",
                achievementPoints = 4.0,
                reputation = null
            )
        }
    }

    private class DemoCharacter(val number: String, val name: String)
}
