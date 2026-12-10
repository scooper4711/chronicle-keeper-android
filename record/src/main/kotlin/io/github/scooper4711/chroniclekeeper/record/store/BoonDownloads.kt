package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.networking.BoonSource
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary

/** The boon library and where its PDFs come from. */
data class BoonDownloads(val library: BoonLibrary, val source: BoonSource)
