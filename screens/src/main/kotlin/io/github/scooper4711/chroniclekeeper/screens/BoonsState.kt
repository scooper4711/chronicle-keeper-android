package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkIndex
import io.github.scooper4711.chroniclekeeper.record.wealth.summary
import java.io.File

/** Where a boon's PDF stands (`BoonRow.State`). */
sealed interface BoonStatus {
    /** The PDF is saved, so its Open, Share and Print buttons show. */
    data class Saved(val file: File) : BoonStatus

    data object Downloading : BoonStatus

    data object NotDownloaded : BoonStatus

    /** paizo.com didn't hand the PDF over. */
    data object Unavailable : BoonStatus
}

/** What the store knows of the boons' PDFs, as the page reads it (`store.boonFiles` and the like). */
data class BoonInputs(
    /** The saved PDFs, by boon ID. */
    val files: Map<String, File> = emptyMap(),
    /** The boons paizo.com didn't hand a PDF over for. */
    val unavailable: Set<String> = emptySet(),
    val isDownloading: Boolean = false,
    /** Whether the app keeps boon PDFs at all (`store.boonDownloads?.library`). */
    val hasLibrary: Boolean = false
)

/** One boon (`BoonRow`): its name, what it does, how many uses are left, the purchase it covers, and its PDF. */
data class BoonRowState(
    val id: String,
    val name: String,
    val summary: String,
    /** "Consumable · 2 left", "Consumable" or "×2"; null for a single boon that isn't consumable. */
    val usesNote: String?,
    /** "Used for Sample Cannon (Sample Hero)": the purchases the user linked to it, of any character; null for none. */
    val usedFor: String?,
    val status: BoonStatus
)

/**
 * The boons section (`BoonsSection`): each boon with its PDF's state, under a title that counts them, and the
 * free rewards waiting to be claimed ("Ready to Claim") above them.
 * The Swift's `whenOnDevice` (an iCloud file that isn't on the device yet) has no counterpart: Android saves the PDFs
 * in the app's own folder, which is always on the device.
 */
data class BoonsState(
    /** "Boons (3)". */
    val title: String,
    val rows: List<BoonRowState>,
    /** Where the PDFs are kept; null while the app keeps none or the character has no boons. */
    val libraryNote: String?,
    /** The free rewards waiting to be claimed, listed at the top of the section and by the sparkle on its title. */
    val claimable: List<ClaimableReward> = emptyList()
) {
    /** "Ready to Claim (2)" over the list; null when nothing waits. */
    val readyTitle: String?
        get() = if (claimable.isEmpty()) null else ClaimText.readyTitle(claimable)

    /** Said when paizo.com lists no boon for the character; null otherwise. */
    val emptyNote: String?
        get() = if (rows.isEmpty()) EMPTY_NOTE else null

    companion object {
        const val EMPTY_NOTE = "No boons on paizo.com for this character."
        const val LIBRARY_NOTE = "The PDFs are kept on this device only."

        /** The Swift's help on each button, which has no hover here: they are the buttons' descriptions. */
        const val OPEN_HELP = "Open the boon's PDF"
        const val SHARE_HELP = "Send the boon's PDF, for example to your GM"
        const val PRINT_HELP = "Print the boon"
        const val UNAVAILABLE_HELP =
            "paizo.com didn't hand over this boon's PDF; some boons need an adventure played first"

        /** The section before any boon is known. */
        val None = BoonsState(title(0), emptyList(), null)

        /** `claimable` is what the character may claim, in the lists' order. */
        fun of(
            boons: List<Boon>,
            inputs: BoonInputs,
            links: AccessLinkIndex,
            claimable: List<ClaimableReward> = emptyList()
        ): BoonsState = BoonsState(
            title = title(boons.size),
            rows = boons.map { rowOf(it, inputs, links) },
            libraryNote = if (inputs.hasLibrary && boons.isNotEmpty()) LIBRARY_NOTE else null,
            claimable = claimable
        )

        private fun title(count: Int) = "Boons ($count)"

        private fun rowOf(boon: Boon, inputs: BoonInputs, links: AccessLinkIndex): BoonRowState {
            val uses = links.uses(AccessLink(boon))
            return BoonRowState(
                id = boon.id,
                name = boon.name,
                summary = boon.summary,
                usesNote = usesNote(boon),
                usedFor = if (uses.isEmpty()) null else "Used for ${uses.summary}",
                status = statusOf(boon, inputs)
            )
        }

        private fun usesNote(boon: Boon): String? {
            // Not `quantity`: paizo.com counts the whole account there, so it isn't this character's (Apple #178).
            if (!boon.isConsumable) return null
            return boon.remainingUses?.let { "Consumable · $it left" } ?: "Consumable"
        }

        private fun statusOf(boon: Boon, inputs: BoonInputs): BoonStatus {
            inputs.files[boon.id]?.let { return BoonStatus.Saved(it) }
            if (boon.id in inputs.unavailable) return BoonStatus.Unavailable
            return if (inputs.isDownloading) BoonStatus.Downloading else BoonStatus.NotDownloaded
        }
    }
}
