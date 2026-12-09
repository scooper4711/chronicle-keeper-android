package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord

/** A purchase that is linked to a boon or a Chronicle Sheet, and whose purchase it is. */
data class AccessLinkUse(
    val characterNumber: String,
    val characterName: String,
    val purchase: Purchase
) {
    val id: String
        get() = "$characterNumber/${purchase.id}"

    /** "Sample Cannon (Sample Hero)". */
    val description: String
        get() = "${purchase.name} ($characterName)"
}

/** "Sample Cannon (Sample Hero), Sample Wayfinder (Sample Friend)". */
val List<AccessLinkUse>.summary: String
    get() = joinToString(", ") { it.description }

/**
 * Every linked purchase of every character, by what it is linked to (R5.10). A boon covers one purchase across the
 * whole account, so linking one has to know where it is used already.
 */
class AccessLinkIndex(characters: List<CharacterRecord>) {
    private val uses: Map<String, List<AccessLinkUse>>

    /** The Chronicle Sheets of duplicate credits (R2.12), which give no access (R5.12). */
    private val uncounted: Set<String>

    init {
        uncounted = characters.flatMap { character ->
            character.sessions.filter { !it.counts }.map { AccessLink(it.session, character).key }
        }.toSet()
        val byKey = mutableMapOf<String, MutableList<AccessLinkUse>>()
        // Swift's tuple comparison of Strings is by Unicode scalar, Kotlin's by UTF-16 unit: the same for BMP text.
        for (character in characters.sortedWith(compareBy({ it.name }, { it.id }))) {
            val purchases = character.settings.wealth.purchases.values.sortedWith(compareBy({ it.addedAt }, { it.id }))
            for (purchase in purchases) {
                val link = purchase.accessLink ?: continue
                byKey.getOrPut(link.key) { mutableListOf() }
                    .add(AccessLinkUse(character.id, character.name, purchase))
            }
        }
        uses = byKey
    }

    /** The purchases linked to this boon or Chronicle Sheet, by character and then in the order they were added. */
    fun uses(link: AccessLink): List<AccessLinkUse> = uses[link.key] ?: emptyList()

    /** Whether the boon or Chronicle Sheet still gives access: false for the sheet of a duplicate credit (R5.12). */
    fun isCounted(link: AccessLink): Boolean = link.key !in uncounted

    /**
     * The other purchases linked to the boon this purchase is linked to. There are some only when two devices each
     * linked the boon before they synced; a Chronicle Sheet may be shared, so it has none.
     */
    fun rivals(use: AccessLinkUse): List<AccessLinkUse> {
        val link = use.purchase.accessLink
        if (link == null || link.kind != AccessLink.Kind.Boon) return emptyList()
        return uses(link).filter { it.id != use.id }
    }

    /** What to tell the user when the purchase's boon is linked to another purchase too; empty when it isn't. */
    fun conflictNote(use: AccessLinkUse): String {
        val rivals = rivals(use)
        if (rivals.isEmpty()) return ""
        return "This boon is also linked to ${rivals.summary}. A boon covers one purchase, so unlink one of them."
    }
}
