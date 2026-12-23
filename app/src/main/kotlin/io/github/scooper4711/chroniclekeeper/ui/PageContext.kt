package io.github.scooper4711.chroniclekeeper.ui

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen

/** What the parts of a character's page share: the screen they act through, the portraits, and how a sheet opens. */
class PageContext(val screen: CharacterPageScreen, val portraits: PortraitStore, val opener: SheetOpener)
