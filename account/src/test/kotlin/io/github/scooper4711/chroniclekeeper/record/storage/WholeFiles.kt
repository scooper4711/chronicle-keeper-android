package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer

/** One saved JSON file of version 0.1 as a whole, with its format number: its name under `saved-format/0.1/files/`. */
class WholeFile<T>(val name: String, val serializer: KSerializer<T>, val value: T)

/** What a repository's folder holds in version 0.1, made-up data built from the types' own saved values. */
object WholeFiles {
    const val FIRST = "123456-2001"
    const val SECOND = "123456-2002"

    val account: AccountSnapshot = SavedFiles.value("AccountSnapshot") as AccountSnapshot
    val rewards: RewardCatalog = SavedFiles.value("RewardCatalog") as RewardCatalog
    val wealth: CharacterWealth = SavedFiles.value("CharacterWealth") as CharacterWealth

    /** The ledger is a file of its own, so the settings in `settings.json` hold none. */
    val settings: Map<String, CharacterSettings> = mapOf(
        FIRST to SavedFiles.value("CharacterSettings") as CharacterSettings,
        SECOND to CharacterSettings(notes = "Sample Friend's notes.")
    )

    /** The settings as the repository holds them: each with its ledger, which the first character has. */
    val settingsWithLedgers: Map<String, CharacterSettings> =
        settings.mapValues { (number, value) -> if (number == FIRST) value.copy(wealth = wealth) else value }

    val settingsSerializer = SortedMapSerializer(String.serializer(), CharacterSettings.serializer())
    val wealthSerializer = SortedMapSerializer(String.serializer(), CharacterWealth.serializer())

    val all: List<WholeFile<*>> = listOf(
        WholeFile("account", AccountSnapshot.serializer(), account),
        WholeFile("rewards", RewardCatalog.serializer(), rewards),
        WholeFile("settings", settingsSerializer, settings),
        WholeFile("wealth", wealthSerializer, mapOf(FIRST to wealth))
    )
}
