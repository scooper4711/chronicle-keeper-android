package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import java.time.Instant

/** Made-up ledger values for the tests of the wealth types. */
object WealthFactory {
    const val NUMBER = "123456-2001"

    fun key(index: Int): String = "1234#$index"

    /** A character with `sessions` scenarios of 4 XP each, played a day apart, keyed "1234#1", "1234#2"... */
    fun record(
        sessions: Int = 3,
        campaign: Campaign = Campaign.Pathfinder2,
        wealth: CharacterWealth = CharacterWealth(),
        startingLevel: Int = 1
    ): CharacterRecord {
        val played = (1..sessions).map { index ->
            SessionFactory.session(
                title = SessionFactory.scenarioTitle(index),
                date = SessionFactory.defaultDate.plusSeconds(index * 86_400L), sessionNumber = index
            )
        }
        val settings = CharacterSettings(startingLevel = startingLevel, wealth = wealth)
        val summary = CharacterSummary(NUMBER, campaign, "Sample Hero", emptyList(), emptyList())
        return CharacterRoster(listOf(summary), played, mapOf(NUMBER to settings)).characters[0]
    }

    fun purchase(
        id: String,
        price: Long,
        after: String = "",
        level: Int = 1,
        rarity: Rarity = Rarity.Common,
        second: Long = 0
    ): Purchase = Purchase(
        id = id,
        name = id,
        level = level,
        rarity = rarity,
        unitPrice = price,
        boughtAfter = after,
        addedAt = Instant.ofEpochSecond(second)
    )
}
