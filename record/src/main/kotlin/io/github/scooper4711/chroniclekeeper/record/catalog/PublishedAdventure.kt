package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange

/**
 * A published adventure as a catalog names it, before the app works out its code and kind. The Swift defines it in
 * `Catalog/AdventureCatalog.swift`; its cover is an address given as text.
 */
data class PublishedAdventure(
    val campaign: Campaign,
    val title: String,
    val levelRange: LevelRange? = null,
    val isRepeatable: Boolean = false,
    val coverArt: String? = null
)
