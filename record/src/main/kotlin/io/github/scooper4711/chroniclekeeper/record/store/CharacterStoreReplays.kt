package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession

// Replays (R2.12): the user says which repeats a Replay covers, as paizo.com shows Replays only as a count.

/** Covers a repeat with a Replay, so it counts normally. */
fun CharacterStore.useReplay(session: PlayedSession, characterNumber: String) {
    update(characterNumber) { settings ->
        settings.copy(
            wealth = settings.wealth.copy(replays = settings.wealth.replays + (session.keyWithinCharacter to true))
        )
    }
}

/** Takes the Replay off a repeat, which then counts for nothing again. */
fun CharacterStore.removeReplay(session: PlayedSession, characterNumber: String) {
    update(characterNumber) { settings ->
        settings.copy(wealth = settings.wealth.copy(replays = settings.wealth.replays - session.keyWithinCharacter))
    }
}
