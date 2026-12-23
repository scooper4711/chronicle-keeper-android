package io.github.scooper4711.chroniclekeeper.screens

/**
 * Which parts of a character's page are folded, kept across launches by the Swift's `AppStorage` keys: the ledger's
 * groups (R5.13) and the page's sections (#98). The app keeps them in the device's preferences, the ledger's and the
 * sections' in a file each; this interface keeps `screens` free of Android.
 */
interface Folds {
    fun isFolded(key: String): Boolean

    fun setFolded(key: String, isFolded: Boolean)

    companion object {
        /** A ledger group's key, as `WealthSection.swift` spells it. */
        fun ledgerKey(characterId: String, foldingKey: String): String = "ledger.$characterId.$foldingKey.folded"

        /**
         * A section's key, as `CollapsibleSection.swift` and `ReputationGrid.swift` spell it: one for every character.
         */
        fun sectionKey(id: String): String = "section.$id.collapsed"
    }
}

/** Folds kept only while the app runs: the demo's, so the demo writes nothing into the user's preferences (#52). */
class MemoryFolds : Folds {
    private val folded = mutableSetOf<String>()

    override fun isFolded(key: String): Boolean = key in folded

    override fun setFolded(key: String, isFolded: Boolean) {
        if (isFolded) folded += key else folded -= key
    }
}
