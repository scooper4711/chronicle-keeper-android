package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession

/**
 * Where the characters' pictures are kept: the user's own beside the account's files, and the demo's apart, so a
 * picture chosen for a demo character never lands among the user's (#52). The demo's settings live only as long as
 * the demo, so its pictures are cleared each time it starts. Not in the Swift, which keeps both in one folder.
 *
 * `demiplane` is the one place outside the device a picture can come from, when the user asks for it.
 */
class PortraitPlaces(val own: PortraitStore, val demo: PortraitStore, val demiplane: DemiplanePictures) {
    init {
        // `clearDemo` empties the demo's folder: were it the user's, a wiring mistake would delete their pictures.
        require(own.folder != demo.folder) { "The demo's portraits need a folder of their own" }
    }

    /** The pictures of the account `mode` shows. */
    fun of(mode: AccountSession.Mode): PortraitStore = if (mode == AccountSession.Mode.Demo) demo else own

    /** Removes every picture of a demo before; a picture that can't be removed stays, unseen, to be tried next time. */
    internal fun clearDemo() {
        demo.list().forEach { name -> runCatching { demo.remove(name) } }
    }
}
