package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore

// What a page looks up in the store before it changes something: a change can arrive after its character is gone.

internal fun CharacterStore.hasCharacter(id: String): Boolean = roster.value.characters.any { it.id == id }

internal fun CharacterStore.playedSession(characterId: String, sessionId: String): PlayedSession? =
    roster.value.characters.firstOrNull { it.id == characterId }
        ?.sessions?.firstOrNull { it.id == sessionId }?.session
