package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalogSource
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import java.time.Instant

/**
 * Free rewards for the demo account to find waiting, worded the way paizo.com words its own. The chronicle boons
 * are made up, as the demo's adventures are.
 */
object DemoRewards {
    /** The demo's lists never change, so they are read once per run. `now` gives the time of the reading. */
    class Source(private val now: () -> Instant = Instant::now) : RewardCatalogSource {
        override suspend fun rewardCatalog(): RewardCatalog = RewardCatalog(offers = offers, fetchedAt = now())
    }

    internal val offers: List<RewardOffer>
        get() = chronicleBoons() + gameRewards()

    /** Valeria played both adventures: one boon, and one adventure whose Chronicle Sheet says which boon she earned. */
    private fun chronicleBoons(): List<RewardOffer> = offers(
        "Chronicle Boons - PFS(2ed)",
        listOf(
            "PFS (2ed) Scenario #6-05: Ashes Over Highhelm Boon A" to
                "Ember Friend: the keepers of the forge remember your help. A made-up boon.",
            "PFS (2ed) Scenario #6-05: Ashes Over Highhelm Boon B" to
                "Ash Walker: the keepers of the forge remember what you let burn. A made-up boon.",
            "PFS (2ed) Scenario #6-09: Glass Sea Pearl" to
                "A made-up boon: hold your breath for a whole scene. " +
                "Must have played PFS2 #6-09: Tides of the Glass Sea to download."
        )
    )

    /** Valeria and Zenobia are Liked by the Horizon Hunters, Zenobia is Admired, and Pip has played two sessions. */
    private fun gameRewards(): List<RewardOffer> = offers(
        "Game Rewards - PFS(2ed)",
        listOf(
            "Skillful Mentor (Envoy's Alliance)" to
                "Help low-level PCs at your table with skill checks. Must be Liked by Envoy's Alliance to obtain.",
            "Rugged Mentor (Horizon Hunters)" to
                "Help low-level PCs at your table with saving throws. Must be Liked by Horizon Hunters to obtain.",
            "Heroic Hustle (Horizon Hunters)" to
                "Gain extra movement speed when spending Hero Points to reroll. " +
                "Must be Admired by Horizon Hunters to obtain.",
            "Wayfinder" to "Gain a free wayfinder. Character must have played 2 sessions to obtain."
        )
    ) + offers(
        "Game Rewards - SFS",
        listOf(
            "Purveyor of Fortunes (Acquisitives)" to
                "Gain extra Reputation for participating in the Retail Incentive Program. " +
                "Must have at least 5 Reputation with the Acquisitives to obtain."
        )
    )

    /** The rows of a list, read as the list's point type; a point type the app doesn't know gives no rows. */
    private fun offers(pointType: String, rows: List<Pair<String, String>>): List<RewardOffer> {
        val type = RewardPointType.parse(pointType) ?: return emptyList()
        return rows.map { (name, summary) -> RewardOffer(type, name, summary) }
    }
}
