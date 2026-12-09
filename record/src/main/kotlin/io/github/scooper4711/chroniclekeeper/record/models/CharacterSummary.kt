package io.github.scooper4711.chroniclekeeper.record.models

import kotlinx.serialization.Serializable

/** A name and a number, such as "Horizon Hunters: 68" or "Fame: 89". */
@Serializable
data class NamedValue(val name: String, val value: Int)

/** One row of the Summary tab: a character and the standing Paizo has recorded for it. */
@Serializable
data class CharacterSummary(
    /** The full Organized Play number, such as "123456-2001". */
    val number: String,
    val campaign: Campaign,
    val name: String,
    /** Reputation per faction, in the site's order. */
    val factions: List<NamedValue>,
    /** Campaign-wide totals the site shows after the factions: Fame, Total Reputation or Prestige. */
    val standing: List<NamedValue>
) {
    val id: String
        get() = number
}
