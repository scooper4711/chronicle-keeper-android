package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import java.time.Instant

/**
 * The free reward lists as paizo.com had them on 2026-11-26: each reward's name and its condition, by list. The
 * fixture is a text file, one row per reward, "name, a broken bar, condition", under a "## list" line for each list.
 */
object RewardConditions {
    private const val BAR = " \u00A6"

    fun offers(): List<RewardOffer> {
        val stream = RewardConditions::class.java.getResourceAsStream("/fixtures/reward-conditions.txt")
            ?: error("Loading the reward conditions: the fixture is not on the class path")
        val text = stream.use { it.readBytes().toString(Charsets.UTF_8) }
        var type: RewardPointType? = null
        val offers = mutableListOf<RewardOffer>()
        for (line in text.split("\n").filter { it.isNotEmpty() }) {
            val bar = line.indexOf(BAR)
            if (line.startsWith("## ")) {
                type = RewardPointType.parse(line.substring(3))
            } else if (!line.startsWith("#") && type != null && bar >= 0) {
                val condition = PageText.trimmedOfSpaces(line.substring(bar + BAR.length))
                offers.add(RewardOffer(type, line.substring(0, bar), condition))
            }
        }
        return offers
    }

    fun offer(name: String): RewardOffer = offers().firstOrNull { it.name == name } ?: error("no reward named $name")

    fun requirement(name: String): RewardRequirement = RewardRequirementParser.requirement(offer(name))
}

/** The adventures a `Played` requirement names; empty for another kind. */
val RewardRequirement.adventures: List<RewardAdventure>
    get() = (this as? RewardRequirement.Played)?.adventures.orEmpty()

val RewardRequirement.kindName: String
    get() = when (this) {
        is RewardRequirement.Played -> "played"
        is RewardRequirement.Reputation -> "reputation"
        is RewardRequirement.Sessions -> "sessions"
        RewardRequirement.Unknown -> "unknown"
    }

/** Characters and boons for the reward tests. */
object RewardFactory {
    /** A character with one session per title, checked against the real lists. */
    fun record(
        campaign: Campaign = Campaign.Pathfinder2,
        factions: List<NamedValue> = emptyList(),
        playing: List<String> = emptyList()
    ): CharacterRecord {
        val summary = CharacterSummary("123456-2001", campaign, "Sample Hero", factions, emptyList())
        val points = SessionPoints(achievementPoints = 4.0, gmCredits = 0.0, campaign = campaign)
        val sessions = playing.mapIndexed { index, title ->
            SessionFactory.session(title = title, points = points, sessionNumber = index + 1)
        }
        return CharacterRoster(listOf(summary), sessions).characters[0]
    }

    fun boon(name: String, character: String = "Sample Hero"): Boon =
        Boon(BoonFields(characterName = character, name = name))

    fun eligibility(): RewardEligibility =
        RewardEligibility(RewardCatalog(RewardConditions.offers(), Instant.now()))

    /** The names of what the character may claim. */
    fun claims(record: CharacterRecord, owning: List<String> = emptyList()): List<String> =
        eligibility().claimable(record, owning.map { boon(it) }).map { it.title }
}
