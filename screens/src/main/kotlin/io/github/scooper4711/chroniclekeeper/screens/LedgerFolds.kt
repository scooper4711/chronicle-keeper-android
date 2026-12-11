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

/** Folds kept only while the app runs: the demo's, so the demo writes nothing into the user's preferences (#52). */
class MemoryLedgerFolds : LedgerFolds {
    private val folded = mutableSetOf<String>()

    override fun isFolded(characterId: String, foldingKey: String): Boolean =
        LedgerFolds.key(characterId, foldingKey) in folded

    override fun setFolded(characterId: String, foldingKey: String, isFolded: Boolean) {
        val key = LedgerFolds.key(characterId, foldingKey)
        if (isFolded) folded += key else folded -= key
    }
}
