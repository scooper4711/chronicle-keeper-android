package io.github.scooper4711.chroniclekeeper.screens

/**
 * Which groups of a character's ledger are folded, kept across launches (R5.13). The app keeps it in the device's
 * preferences; this interface keeps `screens` free of Android.
 */
interface LedgerFolds {
    fun isFolded(characterId: String, foldingKey: String): Boolean

    fun setFolded(characterId: String, foldingKey: String, isFolded: Boolean)

    companion object {
        /** The preference a group's fold is kept under: the Swift's `AppStorage` key. */
        fun key(characterId: String, foldingKey: String): String = "ledger.$characterId.$foldingKey.folded"
    }
}
