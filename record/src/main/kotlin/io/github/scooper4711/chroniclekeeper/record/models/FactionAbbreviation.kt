package io.github.scooper4711.chroniclekeeper.record.models

/**
 * The codes paizo.com's session reporting form gives the factions (EA, SiC, SS-JA), which players write them by.
 * Fame, Total Reputation and Prestige keep their names.
 *
 * A copy of the Swift's table: the census and the Swift's tests, under their own names, keep the two alike.
 */
object FactionAbbreviation {
    /** The code by normalized faction name (lowercase letters and digits only, as in `FactionArt`). */
    private val known: Map<String, String> = mapOf(
        // Pathfinder Society (2nd Edition), as paizo.com's session reporting form lists them
        "envoysalliance" to "EA", "grandarchive" to "GA", "horizonhunters" to "HH",
        "radiantoath" to "RO", "verdantwheel" to "VW", "vigilantseal" to "VS",
        // Pathfinder Society (first edition), likewise
        "darkarchive" to "DA", "exchange" to "EX", "theexchange" to "EX", "grandlodge" to "GL",
        "libertysedge" to "LE", "scarabsages" to "SS", "silvercrusade" to "SiC", "sovereigncourt" to "SOV",
        "concordance" to "TC", "theconcordance" to "TC",
        // Retired before paizo.com's reporting form, so not on it
        "sczarni" to "SZ", "shadowlodge" to "SL", "lanternlodge" to "LL",
        // Starfinder Society (first edition), as paizo.com's session reporting form lists them. Second Seekers
        // has one per leader; "Second Seekers (Ehu)" is how chronicles shorten Ehu Hadif.
        "acquisitives" to "ACQ", "advocates" to "ADV", "cognates" to "COG", "dataphiles" to "DAT",
        "exoguardians" to "EXO", "manifoldhost" to "MH", "wayfinders" to "WAY", "secondseekers" to "SS",
        "secondseekersehuhadif" to "SS-E", "secondseekersehu" to "SS-E", "secondseekersjadnura" to "SS-JA",
        "secondseekersluwazielsebo" to "SS-LE", "secondseekersroheas" to "SS(R)", "secondseekerssarmak" to "SS-SAR"
    )

    /** The apostrophes that stay inside a word: the typewriter one and the typographic one. */
    private val apostrophes = setOf('\'', '’')

    /**
     * The abbreviation for a faction as paizo.com writes it. A faction not in the list gets the first letters of
     * its first two words; a one-word name is kept whole. Lowercase and uppercase are the language-neutral ones,
     * so a Turkish device still finds "silvercrusade".
     */
    fun of(faction: String): String {
        val key = faction.lowercase().filter { it.isLetterOrDigit() }
        known[key]?.let { return it }
        // An apostrophe stays inside its word, so an unknown "Seeker's Lodge" reads "SL", not "SS".
        val words = faction.filterNot { it in apostrophes }
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }
        if (words.size <= 1) return faction
        return words.take(2).map { it.first() }.joinToString("").uppercase()
    }

    /**
     * One line for a folded reputation section: "EA 12 · GA 4 · Fame 56": the factions abbreviated, then the
     * standing (Fame, Total Reputation, Prestige) by its own name.
     */
    fun summary(of: CharacterSummary): String {
        val factions = of.factions.map { "${this.of(it.name)} ${it.value}" }
        val standing = of.standing.map { "${it.name} ${it.value}" }
        return (factions + standing).joinToString(" · ")
    }
}
