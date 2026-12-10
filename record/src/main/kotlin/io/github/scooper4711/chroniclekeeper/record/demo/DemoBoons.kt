package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.networking.BoonSource

/**
 * Made-up boons for the demo account. Their one-page PDFs are drawn by the app module, which hands each boon's
 * drawing to `Source`: the Swift's `pdf(title:text:)`, `page` and `draw` (CoreGraphics and CoreText) are not ported
 * here.
 */
object DemoBoons {
    /**
     * The demo's boon PDFs' folder in the session's temporary folder. The app hands PDFs on only from the folders it
     * names, this one among them, so both read it from here.
     */
    const val FOLDER = "Demo Boons"

    val boons: List<Boon> = listOf(
        boon("Valeria Stonebrook", "Wayfinder", "Gain a free wayfinder.", reward = "r1"),
        boon(
            "Valeria Stonebrook", "Skillful Mentor (Envoy's Alliance)",
            "Help low-level PCs at your table with skill checks.", reward = "r2"
        ),
        boon(
            "Pip Underbough", "Lantern Fair Keepsake", "A made-up boon that only the demo account has.",
            reward = "r3"
        ),
        boon("Zix-7", "Drift Beacon", "A made-up Starfinder boon that can't be downloaded yet.", reward = "r4")
    )

    /**
     * The boon with reward "r4" stands for one paizo.com won't hand over yet. `drawing` draws the PDF of any other
     * boon: the app module supplies it, as the drawing needs CoreGraphics.
     */
    class Source(private val drawing: (Boon) -> ByteArray) : BoonSource {
        override suspend fun pdf(boon: Boon): ByteArray? =
            if (boon.id.endsWith("/r4")) null else drawing(boon)
    }

    // Four arguments, as the Swift has them: the character, the name, the summary and the reward's key.
    private fun boon(character: String, name: String, summary: String, reward: String): Boon = Boon(
        BoonFields(
            characterName = character,
            name = name,
            summary = summary,
            // The count of the name's characters, as the Swift's `character.count` gives it.
            downloadURL = "https://example.com/demo/boon?character=${character.length}&reward=$reward"
        )
    )
}
