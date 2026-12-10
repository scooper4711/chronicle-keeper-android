package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster

/**
 * An account with two Pathfinder characters and a Starfinder one, each with a boon and a session, for linking
 * purchases to boons and Chronicle Sheets (R5.10). The Swift's store is a roster here: the store comes with the
 * storage package.
 */
object LinkFactory {
    const val HERO = "123456-2001"
    const val FRIEND = "123456-2002"
    const val PILOT = "123456-701"

    val cannon: Boon = boon("#6-00: Sample Boon", of = "Sample Friend", reward = "r1")
    val gear: Boon = boon("Sample Alliance Gear", of = "Sample Hero", reward = "r2")
    val beacon: Boon = boon("Sample Beacon", of = "Sample Pilot", reward = "r3")

    fun boon(name: String, of: String, reward: String): Boon = Boon(
        BoonFields(
            characterName = of, name = name,
            downloadURL = "https://example.com/boon?character=${of.length}&reward=$reward"
        )
    )

    /** The account's roster, with these purchases in the characters' ledgers (by character number). */
    fun roster(purchases: Map<String, List<Purchase>> = emptyMap()): CharacterRoster {
        val settings = purchases.mapValues { (_, list) ->
            CharacterSettings(wealth = list.fold(CharacterWealth()) { wealth, purchase -> wealth.add(purchase) })
        }
        val summaries = listOf(
            summary(PILOT, "Sample Pilot", Campaign.Starfinder2),
            summary(FRIEND, "Sample Friend", Campaign.Pathfinder2),
            summary(HERO, "Sample Hero", Campaign.Pathfinder2)
        )
        val sessions = listOf(
            session("#6-04: Sample Scenario 4", number = 1, of = "Sample Hero", player = HERO),
            session("#6-00: Sample Boon Scenario", number = 2, of = "Sample Friend", player = FRIEND),
            session("#1-03: Sample Drift", number = 3, of = "Sample Pilot", player = PILOT)
        )
        return CharacterRoster(summaries, sessions, settings).attaching(listOf(cannon, gear, beacon))
    }

    fun purchase(id: String, linkedTo: AccessLink? = null): Purchase {
        val purchase = WealthFactory.purchase(id, price = 100, rarity = Rarity.Uncommon)
        return if (linkedTo == null) purchase else purchase.linked(linkedTo)
    }

    private fun summary(number: String, name: String, campaign: Campaign): CharacterSummary =
        CharacterSummary(number, campaign, name, emptyList(), emptyList())

    private fun session(title: String, number: Int, of: String, player: String): PlayedSession =
        SessionFactory.session(title = title, sessionNumber = number, characterName = of, playerNumber = player)
}
