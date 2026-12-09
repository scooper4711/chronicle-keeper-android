package io.github.scooper4711.chroniclekeeper.record.rules

import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The advancement rules of a campaign, from Paizo's Guide to Organized Play (see design.md for sources). */
data class CampaignRules(val campaign: Campaign) {
    /** XP needed for each level. */
    val xpPerLevel: Double
        get() = if (isSecondEdition) 12.0 else 3.0

    val maximumLevel: Int
        get() = 20

    /**
     * The levels a new character may begin play at. Second edition characters may begin at 1st, 3rd, 5th or 7th
     * level (Starfinder Society since its launch, Pathfinder Society since the Guide update of 30 July 2026), and
     * "regardless of their starting level, characters begin play with 0 XP"; first edition characters start at 1st.
     */
    val startingLevels: List<Int>
        get() = if (isSecondEdition) listOf(1, 3, 5, 7) else listOf(1)

    /** The chosen starting level when the campaign allows it, otherwise 1st. */
    fun startingLevel(chosen: Int): Int = if (startingLevels.contains(chosen)) chosen else 1

    /** Starfinder Society (second edition) has no factions; the others do. */
    val hasFactions: Boolean
        get() = campaign != Campaign.Starfinder2

    /**
     * The XP an adventure of this kind awards on the normal track, when the Guide fixes it.
     * Every Starfinder Society (second edition) adventure so far awards 4 XP, whatever its kind.
     */
    fun normalXP(kind: AdventureKind): Double? {
        if (campaign == Campaign.Starfinder2) return 4.0
        return if (isSecondEdition) secondEditionXP(kind) else firstEditionXP(kind)
    }

    /** The reputation an adventure of this kind normally awards. Some scenarios add bonus reputation. */
    fun normalReputation(kind: AdventureKind): Double? =
        if (isSecondEdition) secondEditionXP(kind) else firstEditionReputation(kind)

    /**
     * Whether a character could choose slow track on this date. A session without a date counts as allowed.
     */
    fun allowsSlowTrack(on: Instant?): Boolean {
        if (campaign != Campaign.Starfinder2 || on == null) return true
        return !on.isBefore(starfinder2SlowTrackStart)
    }

    private val isSecondEdition: Boolean
        get() = when (campaign) {
            Campaign.Pathfinder2, Campaign.Starfinder2, is Campaign.Other -> true
            Campaign.Pathfinder1, Campaign.Starfinder1 -> false
        }

    private fun secondEditionXP(kind: AdventureKind): Double? = when (kind) {
        AdventureKind.Scenario -> 4.0
        AdventureKind.QuestSeries1, AdventureKind.Bounty -> 1.0
        AdventureKind.QuestSeries2 -> 2.0
        AdventureKind.Adventure -> 12.0
        AdventureKind.Other -> null
    }

    private fun firstEditionXP(kind: AdventureKind): Double? =
        if (kind == AdventureKind.Scenario) 1.0 else null

    private fun firstEditionReputation(kind: AdventureKind): Double? =
        if (kind == AdventureKind.Scenario) 2.0 else null

    companion object {
        /** Slow track came to Starfinder Society (second edition) with the Guide update of 30 July 2026. */
        val starfinder2SlowTrackStart: Instant =
            LocalDate.of(2026, 7, 30).atStartOfDay(ZoneOffset.UTC).toInstant()
    }
}
