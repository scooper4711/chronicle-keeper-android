package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalogSource
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.rewards.RewardEligibility
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive

// The free reward lists, and what each character may claim from them (R1.9, R3.9).

/** Reads the reward lists from this source after a refresh, when the saved copy is missing or has grown old. */
fun CharacterStore.useRewardSource(source: RewardCatalogSource) {
    rewardSource = source
}

/** The rewards a character may claim on paizo.com and hasn't, in the lists' order. */
fun CharacterStore.claimableRewards(number: String): List<ClaimableReward> =
    claimableRewards.value[number] ?: emptyList()

/** Shows the lists saved last time. A copy that can't be read counts as none, and is read again. */
internal fun CharacterStore.loadRewardCatalog() {
    rewardCatalog = try {
        repository.loadRewardCatalog()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        null
    }
    rewardEligibility = rewardCatalog?.let { RewardEligibility(it) }
    findClaimableRewards()
}

/**
 * Reads the lists again when they are due, without holding up whoever asked. One reading runs at a time, and
 * only for an account that has been read. A reading that fails leaves the saved lists and says nothing: the
 * lists are an extra, and the next refresh tries again. A canceled reading goes through as a cancellation.
 */
internal fun CharacterStore.startRewardFetch() {
    val source = rewardSource ?: return
    if (rewardFetch != null || lastRefresh.value == null) return
    if (!(rewardCatalog?.isStale(clock.instant()) ?: true)) return
    scope.launchKept({ rewardFetch = it }) {
        val fresh = try {
            source.rewardCatalog()
        } catch (error: Exception) {
            // A reading that timed out is a failed one; only this job's own cancellation ends it here.
            currentCoroutineContext().ensureActive()
            null
        }
        if (!isActive) return@launchKept
        rewardFetch = null
        if (fresh != null) keep(fresh)
    }
}

/** Waits for the reading under way, if there is one. */
internal suspend fun CharacterStore.waitForRewards() {
    rewardFetch?.join()
}

/** Stops a reading under way, as when signing out. */
internal fun CharacterStore.stopRewardFetch() {
    rewardFetch?.cancel()
    rewardFetch = null
}

/**
 * Saves the lists just read. A reading that found none never replaces lists that are there: the page may have
 * changed, and the next refresh looks again.
 */
private fun CharacterStore.keep(fresh: RewardCatalog) {
    if (fresh.offers.isEmpty() && !(rewardCatalog?.offers?.isEmpty() ?: true)) return
    attempt { repository.saveRewardCatalog(fresh) }
    rewardCatalog = fresh
    rewardEligibility = RewardEligibility(fresh)
    findClaimableRewards()
}

/**
 * Works out each character's claimable rewards from the roster as it is. They depend on the account and the
 * lists, not on the user's settings, so this runs when one of those changes and not on every edit. A character
 * whose name another shares gets none: the Boons tab names only the character, so its boons can't be told
 * (`CharacterRoster.attaching`).
 */
internal fun CharacterStore.findClaimableRewards() {
    val eligibility = rewardEligibility
    if (eligibility == null) {
        mutableClaimableRewards.value = emptyMap()
        return
    }
    val roster = roster.value
    val namesakes = roster.characters.groupBy { it.name.lowercase(Locale.ROOT) }
    val found = LinkedHashMap<String, List<ClaimableReward>>()
    for (record in roster.characters) {
        if (namesakes[record.name.lowercase(Locale.ROOT)]?.size != 1) continue
        val claims = eligibility.claimable(record, roster.boons(record.id))
        if (claims.isNotEmpty()) found[record.id] = claims
    }
    mutableClaimableRewards.value = found
}
