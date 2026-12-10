package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.storage.SecondInstantSerializer
import io.github.scooper4711.chroniclekeeper.record.storage.SortedMapSerializer
import java.time.Instant
import kotlinx.serialization.Serializable

/**
 * Everything the app reads from My Organized Play in one refresh. In the Swift it is in `OrganizedPlayClient.swift`.
 *
 * Saved as `account.json` (see `FileCharacterRepository`). A snapshot made, or saved by an older build, without boons,
 * covers or a card has none. `fetchedAt` is saved to the second and `covers` in key order.
 */
@Serializable
data class AccountSnapshot(
    val characters: List<CharacterSummary>,
    val sessions: List<PlayedSession>,
    val boons: List<Boon> = emptyList(),
    @Serializable(with = SecondInstantSerializer::class)
    val fetchedAt: Instant,
    /** The Summary tab's button for the player's ID card; null in a snapshot saved before the app read it. */
    val card: OrganizedPlayCardLink? = null,
    /**
     * Where each adventure's cover is, as text, by `AdventureEntry.id`. Not from paizo.com: `CoverFinder` looks them
     * up once the account is read, and a refresh carries them over.
     */
    @Serializable(with = SortedMapSerializer::class)
    val covers: Map<String, String> = emptyMap()
)

/** Where boon PDFs come from: paizo.com, or the demo account. */
interface BoonSource {
    /**
     * The boon's PDF, or null when the site answers with a page instead, as for a boon the character can't download
     * yet ("Must have played ... to download").
     */
    suspend fun pdf(boon: Boon): ByteArray?
}
