package io.github.scooper4711.chroniclekeeper.adventures

/** The names Warhorn gives adventures, and the codes it gives their campaigns. */
object WarhornName {
    /** The codes of the four Organized Play campaigns. */
    internal val campaigns = setOf("PFS1", "PFS2", "SFS1", "SFS2")

    /** "PFS2 ", "SFS1: ", "PF2 ", "SF1 " or "PFS " in front of a name. */
    private val campaignPattern = Regex("^[PS]FS?\\p{Nd}?:? ")
    private val seasonPattern = Regex("^(\\p{Nd}+-[\\p{L}\\p{M}\\p{Nd}_]+)")
    private val numberPattern = Regex("^(Bounty|Intro|Quest|One-Shot) (\\p{Nd}+)")

    /**
     * The title the way the Sessions tab mostly spells it: "PFS2 6-04: Sample Scenario" becomes "#6-04: Sample
     * Scenario", and "PF2 Bounty 10: Sample Roundup" becomes "Bounty #10: Sample Roundup".
     */
    fun paizoTitle(name: String): String = name
        .replace(campaignPattern, "")
        .replace(seasonPattern) { "#${it.groupValues[1]}" }
        .replace(numberPattern) { "${it.groupValues[1]} #${it.groupValues[2]}" }
}
