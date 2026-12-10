package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkIndex

// Linking purchases to the boons and Chronicle Sheets that make them legal (R5.10).

/** Where every boon and Chronicle Sheet is used, across all characters. */
val CharacterStore.accessLinks: AccessLinkIndex
    get() = AccessLinkIndex(roster.value.characters)

/**
 * Links one of a character's purchases to a boon or Chronicle Sheet. A boon covers one purchase, so one that
 * is linked elsewhere, on any character, is moved here; a Chronicle Sheet stays with the others it covers.
 */
fun CharacterStore.link(purchaseID: String, characterNumber: String, to: AccessLink) {
    val target = "$characterNumber/$purchaseID"
    if (to.kind == AccessLink.Kind.Boon) {
        for (use in accessLinks.uses(to).filter { it.id != target }) {
            update(use.characterNumber) { it.copy(wealth = it.wealth.unlink(use.purchase.id)) }
        }
    }
    update(characterNumber) { it.copy(wealth = it.wealth.link(purchaseID, to)) }
}

/** Takes the link off a purchase, which brings its marks back. */
fun CharacterStore.unlink(purchaseID: String, characterNumber: String) {
    update(characterNumber) { it.copy(wealth = it.wealth.unlink(purchaseID)) }
}
