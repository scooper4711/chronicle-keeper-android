package io.github.scooper4711.chroniclekeeper.record.models

import java.util.Locale

/**
 * Which factions have a symbol the app may ship: the first edition factions (not the countries) from Paizo's
 * Community Use Package, the Pathfinder Society (2nd Edition) ones from Paizo's faction pages
 * (paizo.com/pathfindersociety/factions), and the Starfinder Society glyph for Total Reputation.
 *
 * This holds the names only. The pictures are the app module's to find and draw, from this repository's own copies.
 */
object FactionArt {
    /** The symbols the app ships, by normalized name (lowercase letters and digits only). */
    val available: Set<String> = setOf(
        "acquisitives", "darkarchive", "dataphiles", "envoysalliance", "exoguardians",
        "grandarchive", "grandlodge", "horizonhunters", "lanternlodge", "libertysedge",
        "radiantoath", "scarabsages", "sczarni", "secondseekers", "shadowlodge", "silvercrusade",
        "sovereigncourt", "theexchange", "totalreputation", "verdantwheel", "vigilantseal", "wayfinders"
    )

    /** The name of the symbol for a faction as paizo.com writes it, or an empty string when there is none. */
    fun symbolName(faction: String): String {
        var name = faction.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        if (name == "exchange") name = "theexchange"
        return if (name in available) name else ""
    }
}
