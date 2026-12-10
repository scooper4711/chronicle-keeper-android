package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.runtime.Composable
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.SessionDetailState

// The parts of a character's page that later packages draw. Each shows nothing yet and is named after the Swift view
// it stands for, so that the page's layout (`PageColumns`) already has its place for it.

/** The gold and purchases ledger (`WealthSection`), only where the campaign has one: package E2 replaces this. */
@Composable
@Suppress("UNUSED_PARAMETER") // The slot's input, which E2 reads.
fun WealthSection(page: CharacterPageState) = Unit

/** The boons (`BoonsSection`): package D9 replaces this. */
@Composable
@Suppress("UNUSED_PARAMETER") // The slot's input, which D9 reads.
fun BoonsSection(page: CharacterPageState) = Unit

/**
 * The session's chronicle sheet (`ChronicleSheetSection`), under its facts: package E5 replaces this. It shows
 * nothing yet.
 */
@Composable
@Suppress("UNUSED_PARAMETER") // The slot's input, which E5 reads.
fun ChronicleSheetSection(detail: SessionDetailState) = Unit
