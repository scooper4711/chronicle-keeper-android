package io.github.scooper4711.chroniclekeeper.ui

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen

/** What the parts of a character's page share: the screen they act through, the portraits, and how a sheet opens. */
class PageContext(val screen: CharacterPageScreen, val portraits: PortraitStore, val opener: SheetOpener)

/** The font feature that gives digits one width, so numbers line up (the Swift's `monospacedDigit`). */
const val TABULAR_DIGITS = "tnum"
