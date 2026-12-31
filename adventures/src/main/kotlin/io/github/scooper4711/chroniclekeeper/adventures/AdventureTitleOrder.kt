package io.github.scooper4711.chroniclekeeper.adventures

/**
 * What adventures' titles are put in order by within one campaign (`AdventureTitleOrder`): whether or not the
 * campaign's code stands before the number. paizo.com writes "SFS2 #1-15: …" beside "Starfinder Society Scenario
 * #1-10: …", which is shown as "#1-10: …". Only for the order: what is shown, stored and matched keeps its code.
 */
object AdventureTitleOrder {
    private const val NUMBER_SIGN = '#'

    /** The codes that `Campaign(code)` in `record` reads. */
    private val campaignCodes: Set<String> = setOf(
        "PFS", "PFS1", "PFS2", "PFS(1ed)", "PFS(2ed)", "SFS", "SFS1", "SFS2", "SFS(1ed)", "SFS(2ed)"
    )

    /** "#1-15: …" for "SFS2 #1-15: …"; "Special #6-00: …" and "Pathfinder Bounty #9: …" stay whole. */
    fun withoutCampaign(title: String): String {
        val code = PageText.trimmedOfSpaces(title.substringBefore(NUMBER_SIGN, missingDelimiterValue = ""))
        return if (code in campaignCodes) title.substring(title.indexOf(NUMBER_SIGN)) else title
    }
}
